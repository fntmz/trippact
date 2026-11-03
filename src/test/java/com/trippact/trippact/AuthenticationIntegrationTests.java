package com.trippact.trippact;

import com.trippact.trippact.account.*;
import com.trippact.trippact.controllers.RoomController;
import com.trippact.trippact.models.Room;
import com.trippact.trippact.models.RoomRepository;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthenticationIntegrationTests extends DatabaseTestSupport {
    private static final String PASSWORD = "Password123!";
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired RoomRepository rooms;
    @Autowired PasswordEncoder passwords;

    @BeforeEach
    void resetAccounts() {
        rooms.deleteAllInBatch();
        users.deleteAllInBatch();
    }

    @Test
    void registrationNormalizesEmailHashesPasswordAndAlwaysCreatesUser() throws Exception {
        mvc.perform(formPost("/register").param("displayName", "  Jad  ")
                        .param("email", " JAD@EXAMPLE.COM ").param("password", PASSWORD)
                        .param("passwordConfirmation", PASSWORD).param("role", "ADMIN").param("id", "1"))
                .andExpect(redirectedUrl("/login?registered"));
        var account = users.findByEmail("jad@example.com").orElseThrow();
        assertThat(account.getDisplayName()).isEqualTo("Jad");
        assertThat(account.getRole()).isEqualTo(AccountRole.USER);
        assertThat(account.getPasswordHash()).isNotEqualTo(PASSWORD);
        assertThat(passwords.matches(PASSWORD, account.getPasswordHash())).isTrue();
    }

    @ParameterizedTest
    @CsvSource({"'   ',person@example.com,Password123!,Password123!",
            "Jad,invalid,Password123!,Password123!",
            "Jad,person@example.com,short,short",
            "Jad,person@example.com,Password123!,Different123!"})
    void invalidRegistrationDoesNotSaveAccount(String name, String email, String password, String confirmation) throws Exception {
        var result = mvc.perform(formPost("/register").param("displayName", name).param("email", email)
                        .param("password", password).param("passwordConfirmation", confirmation))
                .andExpect(status().isOk()).andExpect(view().name("register"))
                .andExpect(model().attributeHasErrors("registerForm"))
                .andExpect(content().string(not(containsString("value=\"" + password + "\""))))
                .andReturn();
        assertThat(result.getResponse().getContentAsString())
                .contains((String) result.getRequest().getSession(false).getAttribute("csrfToken"));
        assertThat(users.count()).isZero();
    }

    @Test
    void passwordMustFitBcryptByteLimit() throws Exception {
        String password = "é".repeat(40);
        mvc.perform(formPost("/register").param("displayName", "Jad")
                        .param("email", "jad@example.com").param("password", password)
                        .param("passwordConfirmation", password))
                .andExpect(status().isOk()).andExpect(model().attributeHasErrors("registerForm"))
                .andExpect(content().string(containsString("72 UTF-8 bytes")));
        assertThat(users.count()).isZero();
    }

    @Test
    void duplicateEmailIsRejectedRegardlessOfCase() throws Exception {
        addUser("jad@example.com", AccountRole.USER);
        mvc.perform(formPost("/register").param("displayName", "Another Jad")
                        .param("email", " JAD@EXAMPLE.COM ").param("password", PASSWORD)
                        .param("passwordConfirmation", PASSWORD))
                .andExpect(status().isOk()).andExpect(model().attributeHasFieldErrors("registerForm", "email"))
                .andExpect(content().string(containsString("An account with this email already exists.")));
        assertThat(users.count()).isEqualTo(1);
    }

    @Test
    void loginStoresPasswordFreeUserRotatesSessionIdAndRenewsCsrfToken() throws Exception {
        var account = addUser("jad@example.com", AccountRole.USER);
        var session = anonymousSession();
        String oldId = session.getId();
        String oldToken = (String) session.getAttribute("csrfToken");
        mvc.perform(formPost("/login", session)
                        .param("email", " JAD@EXAMPLE.COM ").param("password", PASSWORD))
                .andExpect(redirectedUrl("/dashboard"));
        assertThat(session.getId()).isNotEqualTo(oldId);
        assertThat(session.getAttribute("user")).isEqualTo(new AccountService.UserView(
                account.getId(), account.getDisplayName(), account.getEmail(), AccountRole.USER));
        assertThat(session.getAttribute("user").toString()).doesNotContain(PASSWORD, account.getPasswordHash());
        assertThat(session.getAttribute("csrfToken")).isNull();
        mvc.perform(get("/dashboard").session(session)).andExpect(status().isOk())
                .andExpect(view().name("dashboard"))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().string(containsString("Welcome Back!")));
        assertThat(session.getAttribute("csrfToken")).isNotNull().isNotEqualTo(oldToken);
        mvc.perform(post("/logout").session(session).param("_csrf", oldToken))
                .andExpect(status().isForbidden());
        assertThat(session.isInvalid()).isFalse();
    }

    @Test
    void failedLoginHasGenericErrorForExistingAndUnknownEmails() throws Exception {
        addUser("jad@example.com", AccountRole.USER);
        for (String email : new String[]{"jad@example.com", "missing@example.com"}) {
            var session = anonymousSession();
            mvc.perform(formPost("/login", session).param("email", email).param("password", "Wrong123!"))
                    .andExpect(redirectedUrl("/login?error"));
            assertThat(session.getAttribute("user")).isNull();
        }
        mvc.perform(get("/login?error"))
                .andExpect(content().string(containsString("Invalid email or password.")));
    }

    @Test
    void missingOrOversizedLoginPasswordsDoNotAuthenticate() throws Exception {
        addUser("jad@example.com", AccountRole.USER);
        for (String password : new String[]{"", "é".repeat(40), "a".repeat(73)}) {
            var session = anonymousSession();
            mvc.perform(formPost("/login", session).param("email", "jad@example.com").param("password", password))
                    .andExpect(redirectedUrl("/login?error"));
            assertThat(session.getAttribute("user")).isNull();
        }
        mvc.perform(formPost("/login")).andExpect(redirectedUrl("/login?error"));
    }

    @ParameterizedTest
    @EnumSource(AccountRole.class)
    void rolesHaveSeparateHomePagesAndCanUseRoomDashboard(AccountRole role) throws Exception {
        var account = addUser("jad@example.com", role);
        var otherUser = addUser("member@example.com", AccountRole.USER);
        var session = login(account.getEmail());
        assertThat(((AccountService.UserView) session.getAttribute("user")).role()).isEqualTo(role);
        String home = role == AccountRole.ADMIN ? "/admin" : "/dashboard";
        for (String path : new String[]{"/", "/login", "/register"}) {
            mvc.perform(get(path).session(session)).andExpect(redirectedUrl(home));
        }
        mvc.perform(get("/dashboard").session(session))
                .andExpect(status().isOk()).andExpect(view().name("dashboard"))
                .andExpect(model().attributeDoesNotExist("users"))
                .andExpect(content().string(containsString("Welcome Back!")))
                .andExpect(content().string(not(containsString("Admin overview"))))
                .andExpect(content().string(not(containsString("href=\"/admin\""))))
                .andExpect(content().string(not(containsString("Registered users"))))
                .andExpect(content().string(not(containsString(otherUser.getEmail()))))
                .andExpect(content().string(not(containsString(account.getPasswordHash()))));
    }

    @Test
    void adminDashboardListsUsersAndRoomsAndItsFormsWork() throws Exception {
        addUser("admin@example.com", AccountRole.ADMIN);
        var owner = addUser("owner@example.com", AccountRole.USER);
        var room = rooms.save(new Room(owner.getId(), "Admin visible trip", "Vancouver", "abc123",
                new ArrayList<>(List.of(owner.getEmail()))));
        var session = login("admin@example.com");
        mvc.perform(get("/admin").session(session))
                .andExpect(status().isOk()).andExpect(view().name("admin"))
                .andExpect(model().attributeExists("users", "rooms"))
                .andExpect(content().string(containsString(owner.getEmail())))
                .andExpect(content().string(containsString(room.getName())))
                .andExpect(content().string(containsString("value=\"" + session.getAttribute("csrfToken") + "\"")))
                .andExpect(content().string(not(containsString(owner.getPasswordHash()))));
        mvc.perform(post("/admin/rooms/" + room.getId() + "/delete").session(session))
                .andExpect(status().isForbidden());
        assertThat(rooms.existsById(room.getId())).isTrue();
        mvc.perform(formPost("/admin/rooms/" + room.getId() + "/delete", session))
                .andExpect(redirectedUrl("/admin"));
        assertThat(rooms.existsById(room.getId())).isFalse();
        mvc.perform(formPost("/logout", session)).andExpect(redirectedUrl("/login?logout"));
    }

    @Test
    void roomControllerDashboardListsOnlyOwnedAndJoinedRooms() throws Exception {
        var current = addUser("jad@example.com", AccountRole.USER);
        var other = addUser("other@example.com", AccountRole.USER);
        rooms.save(new Room(current.getId(), "Owned trip", "Vancouver", "own123", new ArrayList<>()));
        rooms.save(new Room(other.getId(), "Joined trip", "Toronto", "join12",
                new ArrayList<>(List.of(current.getEmail(), other.getEmail()))));
        rooms.save(new Room(other.getId(), "Private trip", "Calgary", "priv12",
                new ArrayList<>(List.of(other.getEmail()))));
        mvc.perform(get("/dashboard").session(login(current.getEmail())))
                .andExpect(status().isOk()).andExpect(handler().handlerType(RoomController.class))
                .andExpect(model().attribute("rooms", hasSize(2)))
                .andExpect(content().string(containsString("Owned trip")))
                .andExpect(content().string(containsString("Joined trip")))
                .andExpect(content().string(not(containsString("Private trip"))));
    }

    @Test
    void roomsCanBeCreatedJoinedOpenedLeftEditedAndDeletedUsingSessionUser() throws Exception {
        var owner = addUser("owner@example.com", AccountRole.USER);
        var member = addUser("member@example.com", AccountRole.USER);
        var ownerSession = login(owner.getEmail());
        var memberSession = login(member.getEmail());
        mvc.perform(formPost("/rooms/create", ownerSession)
                        .param("name", "  Summer trip  ").param("destination", "  Vancouver  "))
                .andExpect(redirectedUrl("/dashboard"));
        assertThat(rooms.count()).isEqualTo(1);
        var room = rooms.findAll().getFirst();
        assertThat(room.getOwnerId()).isEqualTo(owner.getId());
        assertThat(room.getMembers()).containsExactly(owner.getEmail());
        assertThat(room.getName()).isEqualTo("Summer trip");
        mvc.perform(get("/dashboard").session(ownerSession))
                .andExpect(content().string(containsString(room.getName())));
        mvc.perform(get("/dashboard").session(memberSession))
                .andExpect(content().string(not(containsString(room.getName()))));
        for (int attempt = 0; attempt < 2; attempt++) {
            mvc.perform(formPost("/rooms/join", memberSession)
                            .param("tripCode", " " + room.getTripCode().toUpperCase(java.util.Locale.ROOT) + " "))
                    .andExpect(redirectedUrl("/rooms/" + room.getId()));
        }
        assertThat(rooms.findById(room.getId()).orElseThrow().getMembers())
                .containsExactly(owner.getEmail(), member.getEmail());
        mvc.perform(get("/rooms/" + room.getId()).session(memberSession))
                .andExpect(status().isOk()).andExpect(view().name("room"))
                .andExpect(content().string(containsString("<span>owner</span>")))
                .andExpect(content().string(containsString("<span>member</span>")))
                .andExpect(content().string(not(containsString("Organizer Settings"))));
        mvc.perform(get("/rooms/" + room.getId()).session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Organizer Settings")));
        mvc.perform(get("/dashboard").session(memberSession))
                .andExpect(content().string(containsString(room.getName())));
        mvc.perform(formPost("/rooms/" + room.getId() + "/leave", memberSession))
                .andExpect(redirectedUrl("/dashboard"));
        mvc.perform(get("/dashboard").session(memberSession))
                .andExpect(content().string(not(containsString(room.getName()))));
        mvc.perform(get("/rooms/" + room.getId()).session(memberSession)).andExpect(status().isForbidden());
        mvc.perform(formPost("/rooms/" + room.getId() + "/destination", ownerSession).param("destination", "Toronto"))
                .andExpect(redirectedUrl("/rooms/" + room.getId()));
        assertThat(rooms.findById(room.getId()).orElseThrow().getDestination()).isEqualTo("Toronto");
        mvc.perform(formPost("/rooms/" + room.getId() + "/delete", ownerSession))
                .andExpect(redirectedUrl("/dashboard"));
        assertThat(rooms.existsById(room.getId())).isFalse();
    }

    @Test
    void roomMembershipCanStoreLongAccountEmails() throws Exception {
        String email = "a".repeat(64) + "@" + "b".repeat(60) + "." + "c".repeat(60) + "." + "d".repeat(60) + ".com";
        users.save(new AppUser("Long email", email, passwords.encode(PASSWORD), AccountRole.USER));
        var session = login(email);
        mvc.perform(formPost("/rooms/create", session).param("name", "Long email trip").param("destination", "Vancouver"))
                .andExpect(redirectedUrl("/dashboard"));
        assertThat(rooms.findAll().getFirst().getMembers()).containsExactly(email);
        mvc.perform(get("/dashboard").session(session))
                .andExpect(status().isOk()).andExpect(content().string(containsString("Long email trip")));
    }

    @Test
    void roomMembershipAndOwnershipAreCheckedOnTheServer() throws Exception {
        var owner = addUser("owner@example.com", AccountRole.USER);
        var member = addUser("member@example.com", AccountRole.USER);
        var outsider = addUser("outsider@example.com", AccountRole.USER);
        var room = rooms.save(new Room(owner.getId(), "Private trip", "Vancouver", "abc123",
                new ArrayList<>(List.of(owner.getEmail(), member.getEmail()))));
        var ownerSession = login(owner.getEmail());
        var memberSession = login(member.getEmail());
        var outsiderSession = login(outsider.getEmail());
        mvc.perform(get("/rooms/" + room.getId()).session(outsiderSession)).andExpect(status().isForbidden());
        for (var session : List.of(memberSession, outsiderSession)) {
            mvc.perform(formPost("/rooms/" + room.getId() + "/destination", session).param("destination", "Toronto"))
                    .andExpect(status().isForbidden());
            mvc.perform(formPost("/rooms/" + room.getId() + "/delete", session)).andExpect(status().isForbidden());
        }
        mvc.perform(formPost("/rooms/" + room.getId() + "/leave", ownerSession)).andExpect(status().isForbidden());
        mvc.perform(formPost("/rooms/" + room.getId() + "/leave", outsiderSession)).andExpect(status().isForbidden());
        mvc.perform(get("/rooms/2147483647").session(ownerSession)).andExpect(status().isNotFound());
        mvc.perform(formPost("/rooms/join", outsiderSession).param("tripCode", "missing"))
                .andExpect(redirectedUrl("/dashboard")).andExpect(flash().attributeExists("error"));
        assertThat(rooms.findById(room.getId()).orElseThrow().getDestination()).isEqualTo("Vancouver");
    }

    @Test
    void ordinaryUsersCannotAccessAdminRoutes() throws Exception {
        addUser("jad@example.com", AccountRole.USER);
        var session = login("jad@example.com");
        for (String path : new String[]{"/admin", "/admin/users", "/%61dmin", "/admin;ignored=x"}) {
            mvc.perform(get(URI.create(path)).session(session)).andExpect(status().isForbidden());
        }
        mvc.perform(get("/admin")).andExpect(redirectedUrl("/login"));
    }

    @Test
    void protectedPagesRequireSessionUser() throws Exception {
        for (String path : new String[]{"/", "/dashboard", "/rooms/1", "/admin"}) {
            var result = mvc.perform(get(path)).andExpect(redirectedUrl("/login")).andReturn();
            assertThat(result.getRequest().getSession(false)).isNull();
            mvc.perform(get(path).session(anonymousSession())).andExpect(redirectedUrl("/login"));
        }
        mvc.perform(post("/rooms/join")).andExpect(redirectedUrl("/login"));
    }

    @Test
    void logoutInvalidatesSessionClearsCookieAndProtectedPagesRequireLogin() throws Exception {
        addUser("jad@example.com", AccountRole.USER);
        var session = login("jad@example.com");
        mvc.perform(formPost("/logout", session))
                .andExpect(redirectedUrl("/login?logout"))
                .andExpect(cookie().maxAge("JSESSIONID", 0));
        assertThat(session.isInvalid()).isTrue();
        mvc.perform(get("/dashboard").session(session)).andExpect(redirectedUrl("/login"));
        mvc.perform(get("/dashboard")).andExpect(redirectedUrl("/login"));
    }

    @Test
    void registrationLoginAndLogoutRequireSessionBoundCsrfToken() throws Exception {
        for (String path : new String[]{"/register", "/login"}) {
            mvc.perform(post(path)).andExpect(status().isForbidden());
            var session = anonymousSession();
            mvc.perform(post(path).session(session).param("_csrf", "wrong-token"))
                    .andExpect(status().isForbidden());
            var otherSession = anonymousSession();
            mvc.perform(post(path).session(session).param("_csrf", (String) otherSession.getAttribute("csrfToken")))
                    .andExpect(status().isForbidden());
            assertThat(session.getAttribute("user")).isNull();
        }
        assertThat(users.count()).isZero();
        addUser("jad@example.com", AccountRole.USER);
        var session = login("jad@example.com");
        mvc.perform(post("/logout").session(session)).andExpect(status().isForbidden());
        mvc.perform(post("/logout").session(session).param("_csrf", "wrong-token"))
                .andExpect(status().isForbidden());
        assertThat(session.isInvalid()).isFalse();
        mvc.perform(get("/dashboard").session(session)).andExpect(status().isOk());
        mvc.perform(formPost("/logout", session)).andExpect(redirectedUrl("/login?logout"));
    }

    @Test
    void logoutRequiresPostAndLoggedInUsersSkipAuthPages() throws Exception {
        addUser("jad@example.com", AccountRole.USER);
        var session = login("jad@example.com");
        mvc.perform(get("/logout").session(session)).andExpect(status().isMethodNotAllowed());
        assertThat(session.isInvalid()).isFalse();
        mvc.perform(get("/login").session(session)).andExpect(redirectedUrl("/dashboard"));
        mvc.perform(get("/register").session(session)).andExpect(redirectedUrl("/dashboard"));
    }

    @Test
    void authPagesContainActualCsrfTokensAndStandaloneStyles() throws Exception {
        for (String path : new String[]{"/login", "/register"}) {
            var result = mvc.perform(get(path)).andExpect(status().isOk()).andReturn();
            var token = (String) result.getRequest().getSession(false).getAttribute("csrfToken");
            assertThat(token).isNotBlank();
            assertThat(result.getResponse().getContentAsString())
                    .contains("name=\"_csrf\"", "value=\"" + token + "\"", "/css/auth.css");
        }
        var css = mvc.perform(get("/css/auth.css")).andExpect(status().isOk()).andReturn();
        assertThat(css.getRequest().getSession(false)).isNull();
        addUser("jad@example.com", AccountRole.USER);
        var session = login("jad@example.com");
        mvc.perform(get("/dashboard").session(session))
                .andExpect(status().isOk()).andExpect(content().string(containsString("/rooms/create")))
                .andExpect(content().string(containsString("/rooms/join")))
                .andExpect(content().string(containsString((String) session.getAttribute("csrfToken"))))
                .andExpect(content().string(not(containsString("/trips"))));
    }

    @Test
    void nameIsEscapedInDashboard() throws Exception {
        users.save(new AppUser("<script>alert(1)</script>", "jad@example.com",
                passwords.encode(PASSWORD), AccountRole.USER));
        mvc.perform(get("/dashboard").session(login("jad@example.com")))
                .andExpect(content().string(containsString("&lt;script&gt;")))
                .andExpect(content().string(not(containsString("<script>alert(1)</script>"))));
    }

    private MockHttpSession anonymousSession() throws Exception {
        var result = mvc.perform(get("/login")).andExpect(status().isOk()).andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private MockHttpServletRequestBuilder formPost(String path) throws Exception {
        return formPost(path, anonymousSession());
    }

    private MockHttpServletRequestBuilder formPost(String path, MockHttpSession session) {
        return post(path).session(session).param("_csrf", (String) session.getAttribute("csrfToken"));
    }

    private MockHttpSession login(String email) throws Exception {
        var account = users.findByEmail(email).orElseThrow();
        String home = account.getRole() == AccountRole.ADMIN ? "/admin" : "/dashboard";
        var session = anonymousSession();
        mvc.perform(formPost("/login", session).param("email", email).param("password", PASSWORD))
                .andExpect(redirectedUrl(home));
        mvc.perform(get(home).session(session)).andExpect(status().isOk());
        return session;
    }

    private AppUser addUser(String email, AccountRole role) {
        return users.save(new AppUser(email.substring(0, email.indexOf('@')), email,
                passwords.encode(PASSWORD), role));
    }
}
