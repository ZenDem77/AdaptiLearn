package com.csit321g4.zenzone.adaptilearn.controller;

import com.csit321g4.zenzone.adaptilearn.dto.AuthUserResponse;
import com.csit321g4.zenzone.adaptilearn.dto.AccountOptionResponse;
import com.csit321g4.zenzone.adaptilearn.dto.LoginRequest;
import com.csit321g4.zenzone.adaptilearn.dto.RememberedAccountResponse;
import com.csit321g4.zenzone.adaptilearn.dto.RememberedLoginRequest;
import com.csit321g4.zenzone.adaptilearn.dto.SwitchAccountRequest;
import com.csit321g4.zenzone.adaptilearn.entity.User;
import com.csit321g4.zenzone.adaptilearn.service.RememberedAccountService;
import com.csit321g4.zenzone.adaptilearn.service.SessionAccountService;
import com.csit321g4.zenzone.adaptilearn.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final UserService userService;
    private final SessionAccountService sessionAccountService;
    private final RememberedAccountService rememberedAccountService;
    private final SecurityContextRepository securityContextRepository;
    private final CsrfTokenRepository csrfTokenRepository;

    public AuthController(
            AuthenticationManager authenticationManager,
            UserService userService,
            SessionAccountService sessionAccountService,
            RememberedAccountService rememberedAccountService,
            SecurityContextRepository securityContextRepository,
            CsrfTokenRepository csrfTokenRepository) {
        this.authenticationManager = authenticationManager;
        this.userService = userService;
        this.sessionAccountService = sessionAccountService;
        this.rememberedAccountService = rememberedAccountService;
        this.securityContextRepository = securityContextRepository;
        this.csrfTokenRepository = csrfTokenRepository;
    }

    @PostMapping("/users/login")
    public AuthUserResponse login(
            @Valid @RequestBody LoginRequest credentials,
            HttpServletRequest request,
            HttpServletResponse response) {
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(
                            credentials.email(), credentials.password()));
        } catch (BadCredentialsException exception) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }

        User user = userService.findByEmail(authentication.getName());
        HttpSession existingSession = request.getSession(false);
        if (existingSession != null) {
            sessionAccountService.rememberCurrentAccount(existingSession);
            request.changeSessionId();
        }

        rememberedAccountService.rememberAfterPasswordLogin(request, response, user);
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);
        sessionAccountService.rememberAccount(request.getSession(), user);
        csrfTokenRepository.saveToken(null, request, response);
        return AuthUserResponse.from(user);
    }

    @GetMapping("/auth/remembered-accounts")
    public List<RememberedAccountResponse> rememberedAccounts(
            HttpServletRequest request,
            HttpServletResponse response) {
        return rememberedAccountService.listRememberedAccounts(request, response);
    }

    @PostMapping("/auth/remembered-login")
    public AuthUserResponse rememberedLogin(
            @Valid @RequestBody RememberedLoginRequest rememberedLoginRequest,
            HttpServletRequest request,
            HttpServletResponse response) {
        User user = rememberedAccountService.requireRememberedUser(
                request,
                response,
                rememberedLoginRequest.userId());
        if (request.getSession(false) != null) {
            request.changeSessionId();
        }

        SecurityContext context = sessionAccountService.createSecurityContext(user);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);
        sessionAccountService.rememberAccount(request.getSession(), user);
        csrfTokenRepository.saveToken(null, request, response);
        return AuthUserResponse.from(user);
    }

    @DeleteMapping("/auth/remembered-accounts/{userId}")
    public ResponseEntity<Void> forgetRememberedAccount(
            @PathVariable("userId") Long userId,
            HttpServletRequest request,
            HttpServletResponse response) {
        rememberedAccountService.forgetAccount(request, response, userId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/auth/accounts")
    public List<AccountOptionResponse> accounts(Principal principal, HttpServletRequest request) {
        User user = userService.findByEmail(principal.getName());
        return sessionAccountService.listAccounts(request.getSession(), user);
    }

    @PostMapping("/auth/switch")
    public AuthUserResponse switchAccount(
            @Valid @RequestBody SwitchAccountRequest switchRequest,
            HttpServletRequest request,
            HttpServletResponse response) {
        User user = sessionAccountService.requireRememberedAccount(
                request.getSession(false),
                switchRequest.email());
        SecurityContext context = sessionAccountService.createSecurityContext(user);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);
        return AuthUserResponse.from(user);
    }

    @GetMapping("/auth/me")
    public AuthUserResponse currentUser(Principal principal) {
        return AuthUserResponse.from(userService.findByEmail(principal.getName()));
    }

    @GetMapping("/auth/csrf")
    public Map<String, String> csrfToken(CsrfToken csrfToken) {
        return Map.of("token", csrfToken.getToken());
    }
}
