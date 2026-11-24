package com.pvlbndrnk.messenger.auth.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.pvlbndrnk.messenger.auth.config.AuthConfig;
import com.pvlbndrnk.messenger.auth.service.AuthService;
import com.pvlbndrnk.messenger.security.DatabaseUserDetailsService;
import com.pvlbndrnk.messenger.security.SecurityConfig;
import com.pvlbndrnk.messenger.user.TestUsers;
import com.pvlbndrnk.messenger.user.User;

import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.util.Map;

import tools.jackson.databind.json.JsonMapper;

@WebMvcTest(AuthController.class)
@Import({AuthConfig.class, SecurityConfig.class})
class AuthControllerTest {
    @Autowired private MockMvcTester mvc;
    @Autowired private JsonMapper jsonMapper;

    @MockitoBean private AuthService authService;
    @MockitoBean DatabaseUserDetailsService userDetailsService;

    @Test
    void registerReturnsCreatedUser() {
        User john = TestUsers.create("john", "encoded-secret");
        when(authService.register("john", "secret")).thenReturn(john);

        MvcTestResult result = mvc.post().uri("/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(Map.<String, Object>of(
                        "username", "john",
                        "password", "secret"
                )))
                .exchange();

        assertThat(result)
                .hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .convertTo(InstanceOfAssertFactories.map(String.class, Object.class))
                .isEqualTo(Map.of(
                        "id", john.getId().toString(),
                        "username", "john"
                ));
    }

}