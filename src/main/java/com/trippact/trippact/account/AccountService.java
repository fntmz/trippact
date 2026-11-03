package com.trippact.trippact.account;

import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AccountService {
    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final String dummyPasswordHash;

    public AccountService(UserRepository users, PasswordEncoder passwords) {
        this.users = users;
        this.passwords = passwords;
        this.dummyPasswordHash = passwords.encode("unused-password");
    }

    @Transactional
    public AppUser register(RegisterForm form) {
        if (users.existsByEmail(form.getEmail())) {
            throw new EmailAlreadyRegisteredException();
        }
        return users.saveAndFlush(new AppUser(form.getDisplayName(), form.getEmail(),
                passwords.encode(form.getPassword()), AccountRole.USER));
    }

    public Optional<UserView> authenticate(String email, String password) {
        if (password == null || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            return Optional.empty();
        }
        var user = users.findByEmail(RegisterForm.normalizeEmail(email)).orElse(null);
        // Check a hash even for unknown emails, keeping failed logins similar in cost.
        boolean matches = passwords.matches(password, user == null ? dummyPasswordHash : user.getPasswordHash());
        return user != null && matches ? Optional.of(UserView.from(user)) : Optional.empty();
    }

    public record UserView(Long id, String displayName, String email, AccountRole role) implements Serializable {
        static UserView from(AppUser user) {
            return new UserView(user.getId(), user.getDisplayName(), user.getEmail(), user.getRole());
        }
    }

    public static class EmailAlreadyRegisteredException extends RuntimeException {}
}
