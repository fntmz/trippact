package com.trippact.trippact.account;

import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AccountService {
    private final UserRepository users;
    private final PasswordEncoder passwords;

    public AccountService(UserRepository users, PasswordEncoder passwords) {
        this.users = users;
        this.passwords = passwords;
    }

    @Transactional
    public AppUser register(RegisterForm form) {
        if (users.existsByEmail(form.getEmail())) {
            throw new EmailAlreadyRegisteredException();
        }
        // The role comes from the server, never from registration form data.
        return users.saveAndFlush(new AppUser(form.getDisplayName(), form.getEmail(),
                passwords.encode(form.getPassword()), AccountRole.USER));
    }

    public AppUser requireUser(String email) {
        return users.findByEmail(RegisterForm.normalizeEmail(email))
                .orElseThrow(() -> new UsernameNotFoundException("Invalid email or password."));
    }

    public UserView view(String email) {
        return UserView.from(requireUser(email));
    }

    public List<UserView> listUsers() {
        return users.findAll(Sort.by("id")).stream().map(UserView::from).toList();
    }

    // Only safe presentation fields are passed to views; password hashes stay in the service layer.
    public record UserView(Long id, String displayName, String email, AccountRole role) {
        static UserView from(AppUser user) {
            return new UserView(user.getId(), user.getDisplayName(), user.getEmail(), user.getRole());
        }
    }

    public static class EmailAlreadyRegisteredException extends RuntimeException {}
}
