package com.csit321g4.zenzone.adaptilearn.service;

import com.csit321g4.zenzone.adaptilearn.dto.RememberedAccountResponse;
import com.csit321g4.zenzone.adaptilearn.entity.RememberedAccount;
import com.csit321g4.zenzone.adaptilearn.entity.User;
import com.csit321g4.zenzone.adaptilearn.repository.RememberedAccountRepository;
import com.csit321g4.zenzone.adaptilearn.repository.UserRepository;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.regex.Pattern;

@Service
public class RememberedAccountService {

    private static final String COOKIE_NAME = "ADAPTILEARN_REMEMBERED_DEVICE";
    private static final String COOKIE_PATH = "/api";
    private static final Duration REMEMBER_DURATION = Duration.ofDays(30);
    private static final Pattern TOKEN_PATTERN = Pattern.compile("[A-Za-z0-9_-]{43}");
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final RememberedAccountRepository rememberedAccountRepository;
    private final UserRepository userRepository;
    private final boolean secureCookie;

    public RememberedAccountService(
            RememberedAccountRepository rememberedAccountRepository,
            UserRepository userRepository,
            @Value("${server.servlet.session.cookie.secure:false}") boolean secureCookie) {
        this.rememberedAccountRepository = rememberedAccountRepository;
        this.userRepository = userRepository;
        this.secureCookie = secureCookie;
    }

    @Transactional
    public void rememberAfterPasswordLogin(
            HttpServletRequest request,
            HttpServletResponse response,
            User user) {
        Instant now = Instant.now();
        String deviceToken = readDeviceToken(request, response);
        String tokenHash = deviceToken == null ? null : hashToken(deviceToken);

        if (tokenHash != null) {
            rememberedAccountRepository.deleteByDeviceTokenHashAndExpiresAtLessThanEqual(tokenHash, now);
            if (!rememberedAccountRepository.existsByDeviceTokenHashAndExpiresAtAfter(tokenHash, now)) {
                deviceToken = null;
                tokenHash = null;
            }
        }

        if (deviceToken == null) {
            deviceToken = newDeviceToken();
            tokenHash = hashToken(deviceToken);
        }

        String savedTokenHash = tokenHash;
        RememberedAccount rememberedAccount = rememberedAccountRepository
                .findByDeviceTokenHashAndUser_Id(savedTokenHash, user.getId())
                .orElseGet(() -> {
                    RememberedAccount account = new RememberedAccount();
                    account.setDeviceTokenHash(savedTokenHash);
                    account.setUser(userRepository.getReferenceById(user.getId()));
                    account.setCreatedAt(now);
                    return account;
                });
        rememberedAccount.setExpiresAt(now.plus(REMEMBER_DURATION));
        rememberedAccountRepository.save(rememberedAccount);
        writeDeviceCookie(response, deviceToken, REMEMBER_DURATION);
    }

    @Transactional
    public List<RememberedAccountResponse> listRememberedAccounts(
            HttpServletRequest request,
            HttpServletResponse response) {
        String deviceToken = readDeviceToken(request, response);
        if (deviceToken == null) return List.of();

        String tokenHash = hashToken(deviceToken);
        Instant now = Instant.now();
        rememberedAccountRepository.deleteByDeviceTokenHashAndExpiresAtLessThanEqual(tokenHash, now);
        List<RememberedAccount> accounts =
                rememberedAccountRepository.findAllByDeviceTokenHashAndExpiresAtAfterOrderByCreatedAtAsc(
                        tokenHash, now);
        if (accounts.isEmpty()) {
            clearDeviceCookie(response);
            return List.of();
        }
        return accounts.stream()
                .map(account -> new RememberedAccountResponse(
                        account.getUser().getId(),
                        account.getUser().getFullName(),
                        account.getUser().getEmail()))
                .toList();
    }

    @Transactional
    public User requireRememberedUser(
            HttpServletRequest request,
            HttpServletResponse response,
            Long userId) {
        String deviceToken = readDeviceToken(request, response);
        if (deviceToken == null) throw accountUnavailable();

        String tokenHash = hashToken(deviceToken);
        Instant now = Instant.now();
        rememberedAccountRepository.deleteByDeviceTokenHashAndExpiresAtLessThanEqual(tokenHash, now);
        return rememberedAccountRepository
                .findByDeviceTokenHashAndUser_IdAndExpiresAtAfter(tokenHash, userId, now)
                .map(RememberedAccount::getUser)
                .orElseThrow(RememberedAccountService::accountUnavailable);
    }

    @Transactional
    public void forgetAccount(
            HttpServletRequest request,
            HttpServletResponse response,
            Long userId) {
        String deviceToken = readDeviceToken(request, response);
        if (deviceToken == null) return;

        String tokenHash = hashToken(deviceToken);
        Instant now = Instant.now();
        rememberedAccountRepository.deleteByDeviceTokenHashAndUser_Id(tokenHash, userId);
        rememberedAccountRepository.deleteByDeviceTokenHashAndExpiresAtLessThanEqual(tokenHash, now);
        if (!rememberedAccountRepository.existsByDeviceTokenHashAndExpiresAtAfter(tokenHash, now)) {
            clearDeviceCookie(response);
        }
    }

    @Transactional
    @Scheduled(fixedDelay = 3_600_000)
    public void removeExpiredAccounts() {
        rememberedAccountRepository.deleteByExpiresAtLessThanEqual(Instant.now());
    }

    private String readDeviceToken(HttpServletRequest request, HttpServletResponse response) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) return null;

        for (Cookie cookie : cookies) {
            if (!COOKIE_NAME.equals(cookie.getName())) continue;
            String value = cookie.getValue();
            if (value != null && TOKEN_PATTERN.matcher(value).matches()) return value;
            clearDeviceCookie(response);
            return null;
        }
        return null;
    }

    private void writeDeviceCookie(HttpServletResponse response, String token, Duration maxAge) {
        ResponseCookie cookie = ResponseCookie.from(COOKIE_NAME, token)
                .httpOnly(true)
                .secure(secureCookie)
                .sameSite("Lax")
                .path(COOKIE_PATH)
                .maxAge(maxAge)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private void clearDeviceCookie(HttpServletResponse response) {
        writeDeviceCookie(response, "", Duration.ZERO);
    }

    private static String newDeviceToken() {
        byte[] tokenBytes = new byte[32];
        SECURE_RANDOM.nextBytes(tokenBytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
    }

    private static String hashToken(String token) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.US_ASCII));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private static ResponseStatusException accountUnavailable() {
        return new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Remembered account is unavailable on this device");
    }
}
