package com.trippact.trippact;

import com.trippact.trippact.account.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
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
class AuthenticationIntegrationTests extends DatabaseTestSupport {
    private static final String PASSWORD = "Password123!";
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder passwords;

    @BeforeEach
    void resetAccounts() { users.deleteAllInBatch(); }

    @Test
    void registrationNormalizesEmailHashesPasswordAndAlwaysCreatesUser() throws Exception {
        mvc.perform(post("/register").with(csrf()).param("displayName", "  Jad  ")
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
        mvc.perform(post("/register").with(csrf()).param("displayName", name).param("email", email)
                        .param("password", password).param("passwordConfirmation", confirmation))
                .andExpect(status().isOk()).andExpect(view().name("register"))
                .andExpect(model().attributeHasErrors("registerForm"))
                .andExpect(content().string(not(containsString("value=\"" + password + "\""))));
        assertThat(users.count()).isZero();
    }

    @Test
    void passwordMustFitBcryptByteLimit() throws Exception {
        String password = "é".repeat(40);
        mvc.perform(post("/register").with(csrf()).param("displayName", "Jad")
                        .param("email", "jad@example.com").param("password", password)
                        .param("passwordConfirmation", password))
                .andExpect(status().isOk()).andExpect(model().attributeHasErrors("registerForm"))
                .andExpect(content().string(containsString("72 UTF-8 bytes")));
        assertThat(users.count()).isZero();
    }

    @Test
    void duplicateEmailIsRejectedRegardlessOfCase() throws Exception {
        addUser("jad@example.com", AccountRole.USER);
        mvc.perform(post("/register").with(csrf()).param("displayName", "Another Jad")
                        .param("email", " JAD@EXAMPLE.COM ").param("password", PASSWORD)
                        .param("passwordConfirmation", PASSWORD))
                .andExpect(status().isOk()).andExpect(model().attributeHasFieldErrors("registerForm", "email"))
                .andExpect(content().string(containsString("An account with this email already exists.")));
        assertThat(users.count()).isEqualTo(1);
    }

    @Test
    void loginCreatesSessionAndRotatesSessionId() throws Exception {
        addUser("jad@example.com", AccountRole.USER);
        var session = new MockHttpSession();
        String oldId = session.getId();
        var result = mvc.perform(post("/login").session(session).with(csrf())
                        .param("email", " JAD@EXAMPLE.COM ").param("password", PASSWORD))
                .andExpect(redirectedUrl("/dashboard"))
                .andExpect(authenticated().withUsername("jad@example.com")).andReturn();
        var loggedIn = (MockHttpSession) result.getRequest().getSession(false);
        assertThat(loggedIn.getId()).isNotEqualTo(oldId);
        mvc.perform(get("/dashboard").session(loggedIn)).andExpect(status().isOk())
                .andExpect(view().name("dashboard"))
                .andExpect(content().string(containsString("Welcome Back!")));
    }

    @Test
    void failedLoginHasGenericErrorForExistingAndUnknownEmails() throws Exception {
        addUser("jad@example.com", AccountRole.USER);
        for (String email : new String[]{"jad@example.com", "missing@example.com"}) {
            mvc.perform(post("/login").with(csrf()).param("email", email).param("password", "Wrong123!"))
                    .andExpect(redirectedUrl("/login?error")).andExpect(unauthenticated());
        }
        mvc.perform(get("/login?error"))
                .andExpect(content().string(containsString("Invalid email or password.")));
    }

    @Test
    void adminsHaveTheirRoleViewInsideTomsDashboard() throws Exception {
        var admin = addUser("admin@example.com", AccountRole.ADMIN);
        var member = addUser("member@example.com", AccountRole.USER);
        var login = mvc.perform(post("/login").with(csrf()).param("email", admin.getEmail())
                        .param("password", PASSWORD))
                .andExpect(redirectedUrl("/admin")).andExpect(authenticated().withRoles("ADMIN")).andReturn();
        mvc.perform(get("/admin").session((MockHttpSession) login.getRequest().getSession(false)))
                .andExpect(status().isOk()).andExpect(view().name("dashboard"))
                .andExpect(content().string(containsString("Registered users")))
                .andExpect(content().string(containsString(member.getEmail())))
                .andExpect(content().string(not(containsString(admin.getPasswordHash()))));
        mvc.perform(get("/dashboard").with(user(member.getEmail())))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Registered users"))))
                .andExpect(content().string(not(containsString(admin.getEmail()))));
    }

    @Test
    void ordinaryUsersCannotAccessAdminRoute() throws Exception {
        addUser("jad@example.com", AccountRole.USER);
        mvc.perform(get("/admin").with(user("jad@example.com"))).andExpect(status().isForbidden());
        mvc.perform(get("/admin")).andExpect(redirectedUrl("/login"));
    }

    @Test
    void logoutInvalidatesSessionAndProtectedPagesRequireLogin() throws Exception {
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
    void registrationLoginAndLogoutRequireCsrf() throws Exception {
        for (String path : new String[]{"/register", "/login", "/logout"}) {
            mvc.perform(post(path)).andExpect(status().isForbidden());
        }
    }

    @Test
    void tomsPagesContainActualCsrfTokensAndStandaloneStyles() throws Exception {
        for (String path : new String[]{"/login", "/register"}) {
            var result = mvc.perform(get(path)).andExpect(status().isOk()).andReturn();
            var token = (CsrfToken) result.getRequest().getAttribute("_csrf");
            assertThat(result.getResponse().getContentAsString())
                    .contains("name=\"_csrf\"", token.getToken(), "/css/auth.css");
        }
        addUser("jad@example.com", AccountRole.USER);
        mvc.perform(get("/dashboard").with(user("jad@example.com")))
                .andExpect(status().isOk()).andExpect(content().string(containsString("/rooms/create")))
                .andExpect(content().string(containsString("/rooms/join")))
                .andExpect(content().string(not(containsString("/trips"))));
    }

    @Test
    void nameIsEscapedInDashboard() throws Exception {
        users.save(new AppUser("<script>alert(1)</script>", "jad@example.com",
                passwords.encode(PASSWORD), AccountRole.USER));
        mvc.perform(get("/dashboard").with(user("jad@example.com")))
                .andExpect(content().string(containsString("&lt;script&gt;")))
                .andExpect(content().string(not(containsString("<script>alert(1)</script>"))));
    }

    private AppUser addUser(String email, AccountRole role) {
        return users.save(new AppUser(email.substring(0, email.indexOf('@')), email,
                passwords.encode(PASSWORD), role));
    }
}
