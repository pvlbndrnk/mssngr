package com.pvlbndrnk.messenger.auth.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.pvlbndrnk.messenger.auth.config.AuthConfig;
import com.pvlbndrnk.messenger.auth.exception.InvalidTokenException;
import com.pvlbndrnk.messenger.auth.exception.UserAlreadyExistsException;
import com.pvlbndrnk.messenger.auth.service.AuthService;
import com.pvlbndrnk.messenger.auth.service.LoginResult;
import com.pvlbndrnk.messenger.auth.service.TokenResult;
import com.pvlbndrnk.messenger.security.DatabaseUserDetailsService;
import com.pvlbndrnk.messenger.security.SecurityConfig;
import com.pvlbndrnk.messenger.user.TestUsers;
import com.pvlbndrnk.messenger.user.User;

import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.util.Map;
import java.util.stream.Stream;

import tools.jackson.databind.json.JsonMapper;

@WebMvcTest(AuthController.class)
@Import({AuthConfig.class, SecurityConfig.class})
class AuthControllerTest {

    private static final String ENDPOINT_REGISTER = "/auth/register";
    private static final String ENDPOINT_LOGIN = "/auth/login";
    private static final String ENDPOINT_REFRESH = "/auth/refresh";

    private static final Map<String, Object> CREDENTIALS = Map.of(
            "username", "john",
            "password", "secret"
    );
    private static final Map<String, Object> REFRESH_TOKEN = Map.of(
            "refreshToken", "refresh-token"
    );

    @Autowired private MockMvcTester mvc;
    @Autowired private JsonMapper jsonMapper;

    @MockitoBean private AuthService authService;
    @MockitoBean private DatabaseUserDetailsService userDetailsService;

    private final User john = TestUsers.create("john", "secret");
    private final Map<String, Object> johnJson = Map.of(
            "id", john.getId().toString(),
            "username", "john"
    );

    @Test
    void registerReturnsCreatedUser() {
        when(authService.register("john", "secret")).thenReturn(john);

        MvcTestResult result = post(ENDPOINT_REGISTER, CREDENTIALS);

        assertThat(result).hasStatus(HttpStatus.CREATED);
        assertBody(result, johnJson);
    }

    @Test
    void registerReturnsConflictWhenUsernameIsTaken() {
        when(authService.register("john", "secret"))
                .thenThrow(new UserAlreadyExistsException("User already exists"));

        MvcTestResult result = post(ENDPOINT_REGISTER, CREDENTIALS);

        assertProblem(result, HttpStatus.CONFLICT, "User already exists");
    }

    @Test
    void loginReturnsUserAndTokens() {
        LoginResult loginResult = new LoginResult(john, "access-token", "refresh-token", 300);
        when(authService.login("john", "secret")).thenReturn(loginResult);

        MvcTestResult result = post(ENDPOINT_LOGIN, CREDENTIALS);

        assertThat(result).hasStatus(HttpStatus.CREATED);
        assertBody(result, Map.of(
                "user", johnJson,
                "accessToken", "access-token",
                "refreshToken", "refresh-token",
                "accessTokenExpiresInSeconds", 300
        ));
    }

    @Test
    void loginHidesWhyCredentialsWereRejected() {
        when(authService.login("john", "secret"))
                .thenThrow(new BadCredentialsException("User john not found in table users"));

        MvcTestResult result = post(ENDPOINT_LOGIN, CREDENTIALS);

        assertProblem(result, HttpStatus.UNAUTHORIZED, "Invalid username or password");
    }

    @Test
    void refreshReturnsUserAndNewAccessToken() {
        when(authService.createAccessToken("refresh-token"))
                .thenReturn(new TokenResult(john, "new-access-token", 300));

        MvcTestResult result = post(ENDPOINT_REFRESH, REFRESH_TOKEN);

        assertThat(result).hasStatus(HttpStatus.CREATED);
        assertBody(result, Map.of(
                "user", johnJson,
                "token", "new-access-token",
                "expiresIn", 300
        ));
    }

    @Test
    void refreshRejectsInvalidToken() {
        when(authService.createAccessToken("refresh-token"))
                .thenThrow(new InvalidTokenException());

        MvcTestResult result = post(ENDPOINT_REFRESH, REFRESH_TOKEN);

        assertProblem(result, HttpStatus.UNAUTHORIZED, "Invalid token");
    }

    @Test
    void registerAcceptsUsernameOfMaximumLength() {
        String username = "a".repeat(32);
        when(authService.register(username, "secret")).thenReturn(john);

        MvcTestResult result = post(ENDPOINT_REGISTER, Map.of(
                "username", username,
                "password", "secret"
        ));

        assertThat(result).hasStatus(HttpStatus.CREATED);
    }

    @Test
    void loginAcceptsUsernameOfMaximumLength() {
        String username = "a".repeat(32);
        LoginResult loginResult = new LoginResult(john, "access-token", "refresh-token", 300);
        when(authService.login(username, "secret")).thenReturn(loginResult);

        MvcTestResult result = post(ENDPOINT_LOGIN, Map.of(
                "username", username,
                "password", "secret"
        ));

        assertThat(result).hasStatus(HttpStatus.CREATED);
    }

    @Test
    void unknownRequestFieldsAreIgnored() {
        when(authService.register("john", "secret")).thenReturn(john);

        MvcTestResult result = post(ENDPOINT_REGISTER, Map.of(
                "username", "john",
                "password", "secret",
                "unknown", "value"
        ));

        assertThat(result).hasStatus(HttpStatus.CREATED);
    }

    @ParameterizedTest
    @MethodSource
    void invalidFieldsAreRejected(String uri, Map<String, Object> body) {
        assertThat(post(uri, body)).hasStatus(HttpStatus.BAD_REQUEST);

        verifyNoInteractions(authService);
    }

    static Stream<Arguments> invalidFieldsAreRejected() {
        Stream<Arguments> credentials = Stream.of(ENDPOINT_REGISTER, ENDPOINT_LOGIN).flatMap(uri -> Stream.of(
                argumentSet(uri + " missing username", uri, Map.of("password", "secret")),
                argumentSet(uri + " blank username", uri, Map.of("username", " ", "password", "secret")),
                argumentSet(uri + " long username", uri, Map.of("username", "a".repeat(33), "password", "secret")),
                argumentSet(uri + " missing password", uri, Map.of("username", "john")),
                argumentSet(uri + " blank password", uri, Map.of("username", "john", "password", " "))
        ));
        Stream<Arguments> refreshToken = Stream.of(
                argumentSet(ENDPOINT_REFRESH + " missing token", ENDPOINT_REFRESH, Map.of()),
                argumentSet(ENDPOINT_REFRESH + " blank token", ENDPOINT_REFRESH, Map.of("refreshToken", " "))
        );
        return Stream.concat(credentials, refreshToken);
    }

    @ParameterizedTest
    @ValueSource(strings = {ENDPOINT_REGISTER, ENDPOINT_LOGIN, ENDPOINT_REFRESH})
    void missingBodyIsRejected(String uri) {
        assertThat(mvc.post().uri(uri).contentType(MediaType.APPLICATION_JSON))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    private MvcTestResult post(String uri, Map<String, Object> body) {
        return mvc.post().uri(uri)
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(body))
                .exchange();
    }

    private void assertProblem(MvcTestResult result, HttpStatus status, String detail) {
        assertThat(result)
                .hasStatus(status)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertBody(result, Map.of(
                "title", status.getReasonPhrase(),
                "status", status.value(),
                "detail", detail,
                "instance", result.getRequest().getRequestURI()
        ));
    }

    private void assertBody(MvcTestResult result, Map<String, Object> expected) {
        assertThat(result).bodyJson()
                .convertTo(InstanceOfAssertFactories.map(String.class, Object.class))
                .isEqualTo(expected);
    }
}