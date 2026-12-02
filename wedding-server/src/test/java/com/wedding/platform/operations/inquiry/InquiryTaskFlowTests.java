package com.wedding.platform.operations.inquiry;

import com.wedding.platform.operations.inquiry.persistence.entity.*;
import com.wedding.platform.operations.inquiry.persistence.repository.ConsultationLeadRepository;
import com.wedding.platform.platform.security.JwtService;
import com.wedding.platform.system.account.persistence.entity.SystemUser;
import com.wedding.platform.system.account.persistence.repository.SystemRoleRepository;
import com.wedding.platform.system.account.persistence.repository.SystemUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.util.*;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class InquiryTaskFlowTests {
    @Autowired MockMvc mvc;
    @Autowired ConsultationLeadRepository leads;
    @Autowired SystemUserRepository users;
    @Autowired SystemRoleRepository roles;
    @Autowired JwtService tokens;
    @Autowired JdbcTemplate jdbc;
    String adminToken;
    SystemUser admin;
    LocalDateTime end;

    @BeforeEach void setup() {
        // Isolate dashboard counts from other integration fixtures; the enclosing transaction rolls this back.
        jdbc.update("UPDATE consultation_lead SET is_deleted=true");
        admin = user("13800000971", "ADMIN");
        adminToken = token(admin, List.of("/operations/inquiries"));
        end = LocalDate.now(ZoneId.of("Asia/Shanghai")).plusDays(7).atStartOfDay();
    }

    @Test void taskCountsAreGlobalAndBoundedWithStablePaginationAndExistingFilters() throws Exception {
        List<Long> ids = new ArrayList<>();
        for (int i=0; i<8; i++) {
            var lead = lead("new-"+i, InquiryFollowStatus.NEW, SiteVisitStatus.NOT_REQUESTED, null);
            jdbc.update("UPDATE consultation_lead SET created_at=? WHERE id=?",
                    Instant.parse("2026-01-01T00:00:00Z").plusSeconds(i), lead.getId());
            ids.add(lead.getId());
        }
        var deleted = lead("deleted", InquiryFollowStatus.NEW, SiteVisitStatus.NOT_REQUESTED, null);
        deleted.setDeleted(true); leads.saveAndFlush(deleted);
        var later = lead("follow-later", InquiryFollowStatus.CONTACTED, SiteVisitStatus.NOT_REQUESTED, null);
        var earlier = lead("follow-earlier", InquiryFollowStatus.FOLLOWING, SiteVisitStatus.NOT_REQUESTED, null);
        jdbc.update("UPDATE consultation_lead SET updated_at=? WHERE id=?", Instant.parse("2026-01-02T00:00:00Z"), later.getId());
        jdbc.update("UPDATE consultation_lead SET updated_at=? WHERE id=?", Instant.parse("2026-01-01T00:00:00Z"), earlier.getId());
        mvc.perform(get("/api/admin/inquiries/tasks").header("Authorization",adminToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.generatedAt").exists())
                .andExpect(jsonPath("$.timeZone").value("Asia/Shanghai"))
                .andExpect(jsonPath("$.newInquiries.total").value(8))
                .andExpect(jsonPath("$.newInquiries.items.length()").value(5))
                .andExpect(jsonPath("$.newInquiries.items[0].id").value(ids.get(0)))
                .andExpect(jsonPath("$.followUps.total").value(2))
                .andExpect(jsonPath("$.followUps.items[0].id").value(earlier.getId()));
        mvc.perform(get("/api/admin/inquiries").header("Authorization",adminToken)
                        .param("task","NEW").param("page","1").param("size","5"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(8))
                .andExpect(jsonPath("$.content.length()").value(3))
                .andExpect(jsonPath("$.content[0].id").value(ids.get(5)));
        mvc.perform(get("/api/admin/inquiries").header("Authorization",adminToken)
                        .param("task","NEW").param("keyword","new-7"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get("/api/admin/inquiries").header("Authorization",adminToken)
                        .param("task","NEW").param("followStatus","CONTACTED"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/admin/inquiries").header("Authorization",adminToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(10))
                .andExpect(jsonPath("$.content[0].id").value(ids.get(7)));
    }

    @Test void visitsIncludeOverdueAndMissingSchedulesButExcludeWindowBoundaryAndTerminalLeads() throws Exception {
        var overdue = lead("overdue", InquiryFollowStatus.FOLLOWING, SiteVisitStatus.SCHEDULED, end.minusDays(9));
        var lastDay = lead("last-day", InquiryFollowStatus.CONTACTED, SiteVisitStatus.SCHEDULED, end.minusSeconds(1));
        lead("at-boundary", InquiryFollowStatus.FOLLOWING, SiteVisitStatus.SCHEDULED, end);
        lead("beyond", InquiryFollowStatus.FOLLOWING, SiteVisitStatus.SCHEDULED, end.plusDays(1));
        lead("missing-time", InquiryFollowStatus.NEW, SiteVisitStatus.SCHEDULED, null);
        lead("requested", InquiryFollowStatus.NEW, SiteVisitStatus.REQUESTED, null);
        lead("complete-lead", InquiryFollowStatus.COMPLETED, SiteVisitStatus.REQUESTED, null);
        lead("invalid-lead", InquiryFollowStatus.INVALID, SiteVisitStatus.SCHEDULED, end.minusDays(1));
        lead("complete-visit", InquiryFollowStatus.FOLLOWING, SiteVisitStatus.COMPLETED, end.minusDays(1));
        lead("cancelled-visit", InquiryFollowStatus.FOLLOWING, SiteVisitStatus.CANCELLED, null);
        var deleted = lead("deleted-visit", InquiryFollowStatus.NEW, SiteVisitStatus.REQUESTED, null);
        deleted.setDeleted(true); leads.saveAndFlush(deleted);
        mvc.perform(get("/api/admin/inquiries/tasks").header("Authorization",adminToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.siteVisits.total").value(4))
                .andExpect(jsonPath("$.siteVisits.items[0].id").value(overdue.getId()))
                .andExpect(jsonPath("$.siteVisits.items[1].id").value(lastDay.getId()));
        mvc.perform(get("/api/admin/inquiries").header("Authorization",adminToken).param("task","VISIT"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.content[0].id").value(overdue.getId()));
        mvc.perform(get("/api/admin/inquiries").header("Authorization",adminToken)
                        .param("task","VISIT").param("siteVisitStatus","REQUESTED"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test void tasksAndDirectDetailsRequireAdminAndPermissionAndNeverExposeDeletedLeads() throws Exception {
        var item = lead("detail", InquiryFollowStatus.NEW, SiteVisitStatus.REQUESTED, null);
        item.setSourceCollectionTitle("Historical source"); leads.saveAndFlush(item);
        String creator = token(user("13900000971","CREATOR"), List.of("/operations/inquiries"));
        String noPermission = token(admin,List.of());
        for(String path:List.of("/api/admin/inquiries/tasks","/api/admin/inquiries/"+item.getId())) {
            mvc.perform(get(path)).andExpect(status().isUnauthorized());
            mvc.perform(get(path).header("Authorization",creator)).andExpect(status().isForbidden());
            mvc.perform(get(path).header("Authorization",noPermission)).andExpect(status().isForbidden());
        }
        mvc.perform(get("/api/admin/inquiries/{id}",item.getId()).header("Authorization",adminToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(item.getId()))
                .andExpect(jsonPath("$.sourceCollectionTitle").value("Historical source"));
        item.setDeleted(true); leads.saveAndFlush(item);
        for(long id:new long[]{item.getId(),Long.MAX_VALUE}) {
            mvc.perform(get("/api/admin/inquiries/{id}",id).header("Authorization",adminToken))
                    .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("INQUIRY_NOT_FOUND"));
        }
    }

    private ConsultationLead lead(String name, InquiryFollowStatus status, SiteVisitStatus visit, LocalDateTime at) {
        var lead = new ConsultationLead();
        lead.setName(name); lead.setReferenceCode(UUID.randomUUID().toString().replace("-",""));
        lead.setContact("test-contact"); lead.setServiceNeeds("Flowers"); lead.setSource("WEBSITE");
        lead.setFollowStatus(status); lead.setSiteVisitStatus(visit); lead.setSiteVisitAt(at);
        return leads.saveAndFlush(lead);
    }
    private SystemUser user(String mobile,String roleCode) {
        var user=new SystemUser(); user.setMobile(mobile); user.setPasswordHash("test-only-unused");
        user.setDisplayName("Task test"); user.setAccountType(roleCode); user.setAccountStatus("ACTIVE");
        user.setDeleted(false); user.setMustChangePassword(false); user.setProfileCompleted(true);
        user.setRoles(new HashSet<>(Set.of(roles.findByCodeAndStatus(roleCode,"ACTIVE").orElseThrow())));
        return users.saveAndFlush(user);
    }
    private String token(SystemUser user,List<String> permissions) {return "Bearer "+tokens.issue(user,permissions).value();}
}
