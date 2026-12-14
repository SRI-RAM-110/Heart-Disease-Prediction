package com.heartrisk;

import com.heartrisk.dto.AuthRequest;
import com.heartrisk.dto.AuthResponse;
import com.heartrisk.dto.RegisterRequest;
import com.heartrisk.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class HeartRiskApplicationTests {

    @Autowired
    private AuthService authService;

    @Test
    void contextLoads() {
        assertNotNull(authService);
    }

    @Test
    void testUserRegistrationAndLogin() {
        String uniqueEmail = "testuser_" + UUID.randomUUID().toString().substring(0, 8) + "@heartrisk.com";
        RegisterRequest registerReq = RegisterRequest.builder()
                .name("Dr. Test User")
                .email(uniqueEmail)
                .password("Password@123")
                .build();

        AuthResponse regResp = authService.register(registerReq);
        assertNotNull(regResp);
        assertNotNull(regResp.getToken());
        assertEquals("Dr. Test User", regResp.getName());
        assertEquals(uniqueEmail, regResp.getEmail());

        AuthRequest loginReq = AuthRequest.builder()
                .email(uniqueEmail)
                .password("Password@123")
                .build();

        AuthResponse loginResp = authService.login(loginReq);
        assertNotNull(loginResp);
        assertNotNull(loginResp.getToken());
        assertEquals(uniqueEmail, loginResp.getEmail());
    }
}
