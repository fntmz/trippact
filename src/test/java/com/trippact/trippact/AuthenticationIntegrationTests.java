package com.trippact.trippact;

import com.trippact.trippact.account.*;
import java.net.URI;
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
    @Autowired PasswordEncoder passwords;

    @BeforeEach
    void resetAccounts() { users.deleteAllInBatch(); }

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
    void allRolesUseDashboardWithoutUserDirectory(AccountRole role) throws Exception {
        var account = addUser("jad@example.com", role);
        var otherUser = addUser("member@example.com", AccountRole.USER);
        var session = login(account.getEmail());
        assertThat(((AccountService.UserView) session.getAttribute("user")).role()).isEqualTo(role);
        mvc.perform(get("/").session(session)).andExpect(redirectedUrl("/dashboard"));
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
    void adminRouteIsNoLongerMapped() throws Exception {
        addUser("admin@example.com", AccountRole.ADMIN);
        mvc.perform(get("/admin").session(login("admin@example.com")))
                .andExpect(status().isNotFound());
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
        var session = anonymousSession();
        mvc.perform(formPost("/login", session).param("email", email).param("password", PASSWORD))
                .andExpect(redirectedUrl("/dashboard"));
        mvc.perform(get("/dashboard").session(session)).andExpect(status().isOk());
        return session;
    }

    private AppUser addUser(String email, AccountRole role) {
        return users.save(new AppUser(email.substring(0, email.indexOf('@')), email,
                passwords.encode(PASSWORD), role));
    }
}
