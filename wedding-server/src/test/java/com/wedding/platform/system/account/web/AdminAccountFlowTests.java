package com.wedding.platform.system.account.web;

import com.jayway.jsonpath.JsonPath;
import com.wedding.platform.system.account.persistence.entity.SystemRole;
import com.wedding.platform.system.account.persistence.entity.SystemUser;
import com.wedding.platform.system.account.persistence.repository.SystemRoleRepository;
import com.wedding.platform.system.account.persistence.repository.SystemUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.HashSet;
import java.util.Set;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 后台账号与角色管理流程测试：开账号、权限拦截、防自锁。 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminAccountFlowTests {

    private static final String SUPER_MOBILE = "13800000019";
    private static final String SUPER_PASSWORD = "Super@Test123";
    private static final String STAFF_MOBILE = "13900000019";
    private static final String STAFF_PASSWORD = "Staff@Test123";

    @Autowired private MockMvc mockMvc;
    @Autowired private SystemUserRepository userRepository;
    @Autowired private SystemRoleRepository roleRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @BeforeEach
    void createSuperAdmin() {
        if (userRepository.findByMobileAndDeletedFalse(SUPER_MOBILE).isPresent()) return;
        SystemRole admin = roleRepository.findByCodeAndStatus("ADMIN", "ACTIVE").orElseThrow();
        SystemUser user = new SystemUser();
        user.setMobile(SUPER_MOBILE);
        user.setPasswordHash(passwordEncoder.encode(SUPER_PASSWORD));
        user.setDisplayName("Test Super");
        user.setAccountType("ADMIN");
        user.setAccountStatus("ACTIVE");
        user.setMustChangePassword(false);
        user.setProfileCompleted(true);
        user.setDeleted(false);
        user.setRoles(new HashSet<>(Set.of(admin)));
        userRepository.saveAndFlush(user);
    }

    @Test
    void superAdminOpensAccountAndPermissionsAreEnforced() throws Exception {
        String superToken = login(SUPER_MOBILE, SUPER_PASSWORD);

        String roleJson = mockMvc.perform(post("/api/admin/roles")
                        .header("Authorization", "Bearer " + superToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"只看甄选\",\"permissions\":[\"/shop/products\"]}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Number roleId = JsonPath.read(roleJson, "$.id");

        if (userRepository.findByMobileAndDeletedFalse(STAFF_MOBILE).isEmpty()) {
            mockMvc.perform(post("/api/admin/accounts")
                            .header("Authorization", "Bearer " + superToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(("{\"mobile\":\"%s\",\"initialPassword\":\"%s\",\"displayName\":\"店员\",\"roleIds\":[%d]}")
                                    .formatted(STAFF_MOBILE, STAFF_PASSWORD, roleId.longValue())))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.superAdmin").value(false));
        }

        String staffToken = login(STAFF_MOBILE, STAFF_PASSWORD);
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.permissions[0]").value("/shop/products"));
        // 无账号管理权限：接口层拦截，不只是藏菜单
        mockMvc.perform(get("/api/admin/accounts").header("Authorization", "Bearer " + staffToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/dashboard").header("Authorization", "Bearer " + staffToken))
                .andExpect(status().isForbidden());

        // 防自锁：超级管理员不能停用自己
        Number superId = JsonPath.read(mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + superToken))
                .andReturn().getResponse().getContentAsString(), "$.id");
        mockMvc.perform(patch("/api/admin/accounts/" + superId.longValue() + "/status")
                        .header("Authorization", "Bearer " + superToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DISABLED\"}"))
                .andExpect(status().isBadRequest());
    }

    private String login(String mobile, String password) throws Exception {
        String json = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(("{\"mobile\":\"%s\",\"password\":\"%s\"}").formatted(mobile, password)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.accessToken");
    }
}
