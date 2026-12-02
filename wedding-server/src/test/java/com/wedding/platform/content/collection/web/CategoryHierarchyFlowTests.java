package com.wedding.platform.content.collection.web;

import com.wedding.platform.operations.site.application.ServiceCatalogService;
import com.wedding.platform.system.account.persistence.entity.SystemUser;
import com.wedding.platform.system.account.persistence.repository.SystemRoleRepository;
import com.wedding.platform.system.account.persistence.repository.SystemUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:taxonomy-flow;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CategoryHierarchyFlowTests {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired SystemUserRepository users;
    @Autowired SystemRoleRepository roles;
    @Autowired PasswordEncoder passwords;
    @Autowired ServiceCatalogService services;
    String token;
    String creatorToken;

    @BeforeEach void login() throws Exception {
        token = account("13800000861", "ADMIN");
        creatorToken = account("13900000861", "CREATOR");
    }

    @Test void parentIdIsStoredAsNullAndEveryCategoryIsSelectable() throws Exception {
        var sent = category(1L);
        assertTrue(sent.path("parentId").isNull());
        assertTrue(sent.path("selectable").asBoolean());
        var listing = getJson("/api/public/content/categories");
        var published = find(listing, sent.path("id").asLong());
        assertTrue(published.path("parentId").isNull());
        assertTrue(published.path("selectable").asBoolean());
        postCategory("denied", 1L, creatorToken, 403, null);
    }

    @Test void publicFilterUsesOnlyTheSelectedCategory() throws Exception {
        var firstCategory = category(null);
        var secondCategory = category(firstCategory.path("id").asLong());
        assertTrue(secondCategory.path("parentId").isNull());
        long first = collection(firstCategory.path("id").asLong(), token).path("id").asLong();
        long second = collection(secondCategory.path("id").asLong(), creatorToken).path("id").asLong();
        jdbc.update("UPDATE work_collection SET review_status='APPROVED',publish_status='PUBLISHED',visibility='PUBLIC' WHERE id IN (?,?)", first, second);
        assertEquals(1, getJson("/api/public/collections?categoryId=" + firstCategory.path("id").asLong()).path("totalElements").asInt());
        assertEquals(1, getJson("/api/public/collections?categoryId=" + secondCategory.path("id").asLong()).path("totalElements").asInt());
        var byCategoryName = mapper.readTree(mvc.perform(get("/api/public/collections")
                        .param("keyword", firstCategory.path("name").asText()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertEquals(Set.of(first), ids(byCategoryName.path("content")));
        assertEquals(Set.of(second), ids(mapper.readTree(mvc.perform(get("/api/collections?categoryId=" + secondCategory.path("id").asLong())
                .header("Authorization", creatorToken)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("content")));
    }

    @Test void disablingHidesOnlyThatCategoryAndBlocksNewWorks() throws Exception {
        var category = category(null);
        var work = collection(category.path("id").asLong(), token);
        updateCategory(category, Map.of("status", "DISABLED"), 200, null);
        assertNull(findOrNull(getJson("/api/public/content/categories"), category.path("id").asLong()));
        var options = mapper.readTree(mvc.perform(get("/api/collections/options").header("Authorization", token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertNull(findOrNull(options.path("categories"), category.path("id").asLong()));
        mvc.perform(post("/api/collections").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("title", "disabled category", "categoryId", category.path("id").asLong(), "tagIds", List.of()))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("COLLECTION_CATEGORY_INVALID"));
        mvc.perform(put("/api/collections/" + work.path("id").asLong()).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("title", "existing retained", "categoryId", category.path("id").asLong(), "version", work.path("version").asLong(), "tagIds", List.of()))))
                .andExpect(status().isOk());
    }

    @Test void usedCategoryAndStaleVersionCannotBeSaved() throws Exception {
        var category = category(null);
        collection(category.path("id").asLong(), token);
        mvc.perform(delete("/api/admin/content/categories/" + category.path("id").asLong())
                .param("version", category.path("version").asText()).header("Authorization", token))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CATEGORY_IN_USE"));
        var renamed = updateCategory(category, Map.of("name", "Renamed " + UUID.randomUUID()), 200, null);
        updateCategory(renamed, Map.of("version", 0), 409, "CATEGORY_VERSION_CONFLICT");
    }

    @Test void linkedServiceFollowsTheCategoryNameAndMoveToRootStaysAllowed() throws Exception {
        var category = category(null);
        String groupId = "taxonomy-" + UUID.randomUUID();
        String itemId = "item-" + UUID.randomUUID();
        var settings = mapper.readTree(mvc.perform(get("/api/admin/site/home/services").header("Authorization", token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        var groups = mapper.convertValue(settings.path("groups"), ArrayList.class);
        groups.add(Map.of("id", groupId, "label", "original group", "english", "", "description", "description", "visible", true,
                "categoryIds", List.of(category.path("id").asLong()),
                "options", List.of(Map.of("id", itemId, "label", "original item", "value", "OTHER", "visible", true, "categoryId", category.path("id").asLong()))));
        mvc.perform(put("/api/admin/site/home/services").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("version", settings.path("version").asLong(), "groups", groups))))
                .andExpect(status().isOk());
        String name = "Linked " + UUID.randomUUID();
        category = updateCategory(category, Map.of("name", name), 200, null);
        var resolved = services.publicGroups().stream().filter(group -> groupId.equals(group.id())).findFirst().orElseThrow();
        assertEquals("original group", resolved.label());
        assertEquals(name, resolved.options().get(0).label());
        mvc.perform(delete("/api/admin/content/categories/" + category.path("id").asLong())
                .param("version", category.path("version").asText()).header("Authorization", token))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CATEGORY_SERVICE_LINKED"));
        var moved = updateCategory(category, Map.of("moveToRoot", true), 200, null);
        assertTrue(moved.path("parentId").isNull());
    }

    @Test void aCategoryCanHoldAWorkWithoutAParent() throws Exception {
        var category = category(99L);
        collection(category.path("id").asLong(), token);
    }

    private JsonNode category(Long parent) throws Exception {
        return postCategory("Taxonomy " + UUID.randomUUID(), parent, token, 201, null);
    }
    private JsonNode postCategory(String name, Long parent, String auth, int expected, String code) throws Exception {
        Map<String,Object> body = new LinkedHashMap<>(); body.put("name", name); body.put("sortOrder", 0); body.put("parentId", parent);
        var result = mvc.perform(post("/api/admin/content/categories").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(body))).andExpect(status().is(expected));
        if (code != null) result.andExpect(jsonPath("$.code").value(code));
        return mapper.readTree(result.andReturn().getResponse().getContentAsString());
    }
    private JsonNode updateCategory(JsonNode category, Map<String,Object> changes, int expected, String code) throws Exception {
        Map<String,Object> body = new LinkedHashMap<>(Map.of("name", category.path("name").asText(), "sortOrder", 0, "status", "ACTIVE", "version", category.path("version").asLong()));
        body.putAll(changes);
        var result = mvc.perform(put("/api/admin/content/categories/" + category.path("id").asLong()).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body))).andExpect(status().is(expected));
        if (code != null) result.andExpect(jsonPath("$.code").value(code));
        return mapper.readTree(result.andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
    }
    private JsonNode collection(long category, String auth) throws Exception {
        return mapper.readTree(mvc.perform(post("/api/collections").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("title", "taxonomy work", "categoryId", category, "tagIds", List.of()))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
    }
    private JsonNode getJson(String path) throws Exception { return mapper.readTree(mvc.perform(get(path)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString()); }
    private JsonNode find(JsonNode list, long id) { return Objects.requireNonNull(findOrNull(list, id)); }
    private JsonNode findOrNull(JsonNode list, long id) { for (var node : list) if (node.path("id").asLong() == id) return node; return null; }
    private Set<Long> ids(JsonNode list) { Set<Long> ids = new HashSet<>(); list.forEach(n -> ids.add(n.path("id").asLong())); return ids; }
    private String account(String mobile, String role) throws Exception {
        if (users.findByMobileAndDeletedFalse(mobile).isEmpty()) {
            var user = new SystemUser(); user.setMobile(mobile); user.setPasswordHash(passwords.encode("Hierarchy@Test123"));
            user.setAccountType(role); user.setDisplayName(role); user.setAccountStatus("ACTIVE"); user.setMustChangePassword(false); user.setProfileCompleted(true);
            user.setRoles(new HashSet<>(Set.of(roles.findByCodeAndStatus(role, "ACTIVE").orElseThrow()))); users.saveAndFlush(user);
        }
        return "Bearer " + mapper.readTree(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("mobile", mobile, "password", "Hierarchy@Test123"))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("accessToken").asText();
    }
}
