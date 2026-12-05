package com.csit321g4.zenzone.adaptilearn.service;

import com.csit321g4.zenzone.adaptilearn.dto.AccountOptionResponse;
import com.csit321g4.zenzone.adaptilearn.entity.User;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import jakarta.servlet.http.HttpSession;
import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class SessionAccountService {

    private static final String SESSION_ATTRIBUTE = SessionAccountService.class.getName() + ".accounts";

    private final UserService userService;

    public SessionAccountService(UserService userService) {
        this.userService = userService;
    }

    public void rememberCurrentAccount(HttpSession session) {
        if (session == null) return;
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return;
        }
        rememberAccount(session, userService.findByEmail(authentication.getName()));
    }

    public void rememberAccount(HttpSession session, User user) {
        Map<String, SessionAccount> accounts = accountsIn(session);
        accounts.put(user.getEmail().trim().toLowerCase(Locale.ROOT), SessionAccount.from(user));
        session.setAttribute(SESSION_ATTRIBUTE, accounts);
    }

    public List<AccountOptionResponse> listAccounts(HttpSession session, User currentUser) {
        rememberAccount(session, currentUser);
        return accountsIn(session).values().stream()
                .map(account -> new AccountOptionResponse(
                        account.id(),
                        account.fullName(),
                        account.email()))
                .toList();
    }

    public User requireRememberedAccount(HttpSession session, String email) {
        if (session == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Account is not available in this session");
        }
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        SessionAccount account = accountsIn(session).get(normalizedEmail);
        if (account == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Account is not available in this session");
        }

        User user = userService.findByEmail(normalizedEmail);
        if (!user.getId().equals(account.id())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Account is not available in this session");
        }
        return user;
    }

    public SecurityContext createSecurityContext(User user) {
        Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(
                user.getEmail(),
                null,
                List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name())));
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        return context;
    }

    private Map<String, SessionAccount> accountsIn(HttpSession session) {
        Object value = session.getAttribute(SESSION_ATTRIBUTE);
        if (value == null) return new LinkedHashMap<>();
        if (!(value instanceof Map<?, ?> storedAccounts)) {
            throw new IllegalStateException("Invalid account-switch session state");
        }

        Map<String, SessionAccount> accounts = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : storedAccounts.entrySet()) {
            if (!(entry.getKey() instanceof String email)
                    || !(entry.getValue() instanceof SessionAccount account)) {
                throw new IllegalStateException("Invalid account-switch session entry");
            }
            accounts.put(email, account);
        }
        return accounts;
    }

    private record SessionAccount(Long id, String fullName, String email) implements Serializable {

        private static SessionAccount from(User user) {
            return new SessionAccount(user.getId(), user.getFullName(), user.getEmail());
        }
    }
}
