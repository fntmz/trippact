package com.trippact.trippact;

import com.trippact.trippact.account.*;
import com.trippact.trippact.trip.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PrototypeIntegrationTests {
    private static final String PASSWORD = "Password123!";

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired TripRepository trips;
    @Autowired MembershipRepository memberships;
    @Autowired TripService tripService;
    @Autowired PasswordEncoder passwords;
    @Autowired ApplicationContext context;

    @BeforeEach
    void resetDatabase() {
        memberships.deleteAllInBatch();
        trips.deleteAllInBatch();
        users.deleteAllInBatch();
    }

    @Test
    void registrationNormalizesEmailHashesPasswordAndIgnoresRequestedRole() throws Exception {
        mvc.perform(post("/register").with(csrf())
                        .param("displayName", "  Jad  ").param("email", "  JAD@EXAMPLE.COM  ")
                        .param("password", PASSWORD).param("passwordConfirmation", PASSWORD)
                        .param("role", "ADMIN").param("id", "1"))
                .andExpect(redirectedUrl("/login?registered"));

        var jad = users.findByEmail("jad@example.com").orElseThrow();
        assertThat(jad.getDisplayName()).isEqualTo("Jad");
        assertThat(jad.getRole()).isEqualTo(AccountRole.USER);
        assertThat(jad.getPasswordHash()).isNotEqualTo(PASSWORD).startsWith("$2");
        assertThat(passwords.matches(PASSWORD, jad.getPasswordHash())).isTrue();
    }

    @ParameterizedTest
    @CsvSource({"'   ',person@example.com,Password123!,Password123!",
            "Jad,invalid,Password123!,Password123!",
            "Jad,person@example.com,short,short",
            "Jad,person@example.com,Password123!,Different123!"})
    void registrationRejectsInvalidInput(String name, String email, String password, String confirmation) throws Exception {
        mvc.perform(post("/register").with(csrf()).param("displayName", name).param("email", email)
                        .param("password", password).param("passwordConfirmation", confirmation))
                .andExpect(status().isOk()).andExpect(view().name("register"))
                .andExpect(model().attributeHasErrors("registerForm"))
                .andExpect(content().string(not(containsString("value=\"" + password + "\""))));
        assertThat(users.count()).isZero();
    }

    @Test
    void registrationRejectsPasswordsExceedingBcryptByteLimit() throws Exception {
        String password = "é".repeat(40);
        mvc.perform(post("/register").with(csrf()).param("displayName", "Jad")
                        .param("email", "jad@example.com").param("password", password)
                        .param("passwordConfirmation", password))
                .andExpect(status().isOk()).andExpect(model().attributeHasErrors("registerForm"))
                .andExpect(content().string(containsString("72 UTF-8 bytes")));
        assertThat(users.count()).isZero();
    }

    @Test
    void duplicateRegistrationIsCaseInsensitive() throws Exception {
        addUser("jad@example.com", AccountRole.USER);
        mvc.perform(post("/register").with(csrf()).param("displayName", "Another Jad")
                        .param("email", " JAD@EXAMPLE.COM ").param("password", PASSWORD)
                        .param("passwordConfirmation", PASSWORD))
                .andExpect(status().isOk()).andExpect(model().attributeHasFieldErrors("registerForm", "email"))
                .andExpect(content().string(containsString("An account with this email already exists.")));
        assertThat(users.count()).isEqualTo(1);
    }

    @Test
    void loginEstablishesSessionRotatesItsIdAndNormalizesEmail() throws Exception {
        addUser("jad@example.com", AccountRole.USER);
        var before = new MockHttpSession();
        String beforeId = before.getId();
        var result = mvc.perform(post("/login").session(before).with(csrf())
                        .param("email", " JAD@EXAMPLE.COM ").param("password", PASSWORD))
                .andExpect(redirectedUrl("/dashboard")).andExpect(authenticated().withUsername("jad@example.com"))
                .andReturn();
        var session = (MockHttpSession) result.getRequest().getSession(false);
        assertThat(session).isNotNull();
        assertThat(session.getId()).isNotEqualTo(beforeId);
        mvc.perform(get("/dashboard").session(session)).andExpect(status().isOk())
                .andExpect(content().string(containsString("My trips")));
    }

    @Test
    void adminLogsIntoSeparateOverview() throws Exception {
        addUser("admin@example.com", AccountRole.ADMIN);
        var result = mvc.perform(post("/login").with(csrf()).param("email", "admin@example.com")
                        .param("password", PASSWORD))
                .andExpect(redirectedUrl("/admin")).andExpect(authenticated().withRoles("ADMIN")).andReturn();
        mvc.perform(get("/admin").session((MockHttpSession) result.getRequest().getSession(false)))
                .andExpect(status().isOk()).andExpect(view().name("admin"));
    }

    @Test
    void failedLoginDoesNotRevealWhetherAccountExists() throws Exception {
        addUser("jad@example.com", AccountRole.USER);
        for (String email : new String[]{"jad@example.com", "missing@example.com"}) {
            mvc.perform(post("/login").with(csrf()).param("email", email).param("password", "Wrong123!"))
                    .andExpect(redirectedUrl("/login?error")).andExpect(unauthenticated());
        }
        mvc.perform(get("/login?error")).andExpect(content().string(containsString("Invalid email or password.")))
                .andExpect(content().string(not(containsString("UsernameNotFoundException"))));
    }

    @Test
    void logoutInvalidatesSessionAndRemovesProtectedAccess() throws Exception {
        addUser("jad@example.com", AccountRole.USER);
        var login = mvc.perform(post("/login").with(csrf()).param("email", "jad@example.com")
                .param("password", PASSWORD)).andReturn();
        var session = (MockHttpSession) login.getRequest().getSession(false);
        mvc.perform(post("/logout").session(session).with(csrf()))
                .andExpect(redirectedUrl("/login?logout")).andExpect(unauthenticated());
        assertThat(session.isInvalid()).isTrue();
        mvc.perform(get("/dashboard")).andExpect(redirectedUrl("/login"));
    }

    @Test
    void loginAndRegistrationPagesRenderCsrfTokens() throws Exception {
        for (String path : new String[]{"/login", "/register"}) {
            var result = mvc.perform(get(path)).andExpect(status().isOk()).andReturn();
            var token = (CsrfToken) result.getRequest().getAttribute("_csrf");
            assertThat(result.getResponse().getContentAsString()).contains("name=\"_csrf\"", token.getToken());
        }
    }

    @Test
    void mutationsRequireCsrfIncludingLoginAndLogout() throws Exception {
        for (String path : new String[]{"/register", "/login", "/logout", "/trips", "/trips/join"}) {
            mvc.perform(post(path).with(user("jad@example.com"))).andExpect(status().isForbidden());
        }
        mvc.perform(post("/register").with(csrf().useInvalidToken())).andExpect(status().isForbidden());
        assertThat(users.count()).isZero();
        assertThat(trips.count()).isZero();
    }

    @Test
    void regularUsersCannotAccessAdminRoutes() throws Exception {
        addUser("jad@example.com", AccountRole.USER);
        mvc.perform(get("/admin").with(user("jad@example.com").roles("USER")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/admin")).andExpect(redirectedUrl("/login"));
    }

    @Test
    void creatingTripAddsOrganizerAndOnlyShowsItOnTheirDashboard() throws Exception {
        var organizer = addUser("jad@example.com", AccountRole.USER);
        addUser("friend@example.com", AccountRole.USER);
        mvc.perform(post("/trips").with(user(organizer.getEmail())).with(csrf())
                        .param("name", " Weekend away ").param("destination", " Whistler ")
                        .param("organizer.id", "999").param("joinCode", "chosen-by-client"))
                .andExpect(status().is3xxRedirection());
        var trip = trips.findAll().getFirst();
        assertThat(trip.getName()).isEqualTo("Weekend away");
        assertThat(trip.getDestination()).isEqualTo("Whistler");
        assertThat(trip.getJoinCode()).matches("[A-F0-9]{32}");
        assertThat(memberships.findByTripIdAndUserId(trip.getId(), organizer.getId()).orElseThrow().getRole())
                .isEqualTo(MembershipRole.ORGANIZER);
        mvc.perform(get("/dashboard").with(user(organizer.getEmail())))
                .andExpect(content().string(containsString("Weekend away")));
        mvc.perform(get("/dashboard").with(user("friend@example.com")))
                .andExpect(content().string(not(containsString("Weekend away"))));
    }

    @Test
    void invalidTripDoesNotCreateRoomOrMembership() throws Exception {
        addUser("jad@example.com", AccountRole.USER);
        mvc.perform(post("/trips").with(user("jad@example.com")).with(csrf())
                        .param("name", " ").param("destination", " "))
                .andExpect(status().isOk()).andExpect(model().attributeHasFieldErrors("tripForm", "name", "destination"));
        assertThat(trips.count()).isZero();
        assertThat(memberships.count()).isZero();
    }

    @Test
    void joiningByCodeIsCaseInsensitiveAndIdempotent() throws Exception {
        var organizer = addUser("jad@example.com", AccountRole.USER);
        var member = addUser("friend@example.com", AccountRole.USER);
        var trip = createTrip(organizer.getEmail());
        for (int i = 0; i < 2; i++) {
            mvc.perform(post("/trips/join").with(user(member.getEmail())).with(csrf())
                            .param("code", " " + trip.getJoinCode().toLowerCase() + " "))
                    .andExpect(redirectedUrl("/trips/" + trip.getId()));
        }
        assertThat(memberships.countByTripId(trip.getId())).isEqualTo(2);
        assertThat(memberships.findByTripIdAndUserId(trip.getId(), member.getId()).orElseThrow().getRole())
                .isEqualTo(MembershipRole.MEMBER);
        tripService.join(organizer.getEmail(), trip.getJoinCode());
        assertThat(memberships.findByTripIdAndUserId(trip.getId(), organizer.getId()).orElseThrow().getRole())
                .isEqualTo(MembershipRole.ORGANIZER);
    }

    @Test
    void concurrentJoinRequestsCreateOneMembership() throws Exception {
        addUser("jad@example.com", AccountRole.USER);
        addUser("friend@example.com", AccountRole.USER);
        var trip = createTrip("jad@example.com");
        var start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> { start.await(); return tripService.join("friend@example.com", trip.getJoinCode()); });
            var second = executor.submit(() -> { start.await(); return tripService.join("friend@example.com", trip.getJoinCode()); });
            start.countDown();
            assertThat(first.get()).isEqualTo(trip.getId());
            assertThat(second.get()).isEqualTo(trip.getId());
        }
        assertThat(memberships.countByTripId(trip.getId())).isEqualTo(2);
    }

    @Test
    void invitationLinkSurvivesLoginAndRequiresPostConfirmation() throws Exception {
        addUser("jad@example.com", AccountRole.USER);
        addUser("friend@example.com", AccountRole.USER);
        var trip = createTrip("jad@example.com");
        String path = "/join/" + trip.getJoinCode();
        var invitation = mvc.perform(get(path)).andExpect(redirectedUrl("/login")).andReturn();
        var session = (MockHttpSession) invitation.getRequest().getSession(false);
        var login = mvc.perform(post("/login").session(session).with(csrf())
                        .param("email", "friend@example.com").param("password", PASSWORD))
                .andExpect(redirectedUrlPattern("http://localhost" + path + "*" )).andReturn();
        var authenticatedSession = (MockHttpSession) login.getRequest().getSession(false);
        mvc.perform(get(path).session(authenticatedSession)).andExpect(status().isOk())
                .andExpect(content().string(containsString("Confirm and join trip")));
        assertThat(memberships.countByTripId(trip.getId())).isEqualTo(1);
        mvc.perform(post("/trips/join").session(authenticatedSession).with(csrf()).param("code", trip.getJoinCode()))
                .andExpect(redirectedUrl("/trips/" + trip.getId()));
        assertThat(memberships.countByTripId(trip.getId())).isEqualTo(2);
    }

    @Test
    void invalidInvitationsFailWithoutAddingMembership() throws Exception {
        addUser("jad@example.com", AccountRole.USER);
        for (String code : new String[]{"invalid", "A".repeat(32)}) {
            mvc.perform(post("/trips/join").with(user("jad@example.com")).with(csrf()).param("code", code))
                    .andExpect(status().isOk()).andExpect(model().attributeHasFieldErrors("joinForm", "code"));
            mvc.perform(get("/join/" + code).with(user("jad@example.com"))).andExpect(status().isNotFound());
        }
        assertThat(memberships.count()).isZero();
    }

    @Test
    void outsidersIncludingAdminsCannotReadTripRooms() throws Exception {
        addUser("jad@example.com", AccountRole.USER);
        addUser("outsider@example.com", AccountRole.USER);
        addUser("admin@example.com", AccountRole.ADMIN);
        var trip = createTrip("jad@example.com");
        mvc.perform(get("/trips/" + trip.getId()).with(user("outsider@example.com")))
                .andExpect(status().isNotFound()).andExpect(content().string(not(containsString("Weekend away"))));
        mvc.perform(get("/trips/" + trip.getId()).with(user("admin@example.com").roles("ADMIN")))
                .andExpect(status().isNotFound());
        mvc.perform(get("/trips/999999").with(user("jad@example.com"))).andExpect(status().isNotFound());
    }

    @Test
    void onlyOrganizerSeesInvitationButAllMembersCanReadRoom() throws Exception {
        addUser("jad@example.com", AccountRole.USER);
        addUser("friend@example.com", AccountRole.USER);
        var trip = createTrip("jad@example.com");
        tripService.join("friend@example.com", trip.getJoinCode());
        mvc.perform(get("/trips/" + trip.getId()).with(user("jad@example.com")))
                .andExpect(status().isOk()).andExpect(content().string(containsString(trip.getJoinCode())))
                .andExpect(content().string(containsString("ORGANIZER"))).andExpect(content().string(containsString("MEMBER")));
        mvc.perform(get("/trips/" + trip.getId()).with(user("friend@example.com")))
                .andExpect(status().isOk()).andExpect(content().string(containsString("Weekend away")))
                .andExpect(content().string(not(containsString(trip.getJoinCode()))));
    }

    @Test
    void adminOverviewExposesOnlySafeUserAndTripSummaries() throws Exception {
        var organizer = addUser("jad@example.com", AccountRole.USER);
        var admin = addUser("admin@example.com", AccountRole.ADMIN);
        var trip = createTrip(organizer.getEmail());
        mvc.perform(get("/admin").with(user(admin.getEmail()).roles("ADMIN")))
                .andExpect(status().isOk()).andExpect(content().string(containsString(organizer.getEmail())))
                .andExpect(content().string(containsString("Weekend away")))
                .andExpect(content().string(not(containsString(organizer.getPasswordHash()))))
                .andExpect(content().string(not(containsString(admin.getPasswordHash()))))
                .andExpect(content().string(not(containsString(trip.getJoinCode()))));
    }

    @Test
    void userSuppliedTextIsEscapedInPages() throws Exception {
        var owner = users.save(new AppUser("<script>alert(1)</script>", "jad@example.com",
                passwords.encode(PASSWORD), AccountRole.USER));
        mvc.perform(get("/dashboard").with(user(owner.getEmail())))
                .andExpect(content().string(containsString("&lt;script&gt;")))
                .andExpect(content().string(not(containsString("<script>alert(1)</script>"))));
    }

    @Test
    void automatedTestsDoNotEnableLocalDemoSeeder() {
        assertThat(context.containsBean("demoAdmin")).isFalse();
        assertThat(users.findByEmail("admin@trippact.local")).isEmpty();
    }

    private AppUser addUser(String email, AccountRole role) {
        return users.save(new AppUser(email.substring(0, email.indexOf('@')), email,
                passwords.encode(PASSWORD), role));
    }

    private Trip createTrip(String email) {
        var form = new TripForm();
        form.setName("Weekend away");
        form.setDestination("Whistler");
        return trips.findById(tripService.create(email, form)).orElseThrow();
    }
}
