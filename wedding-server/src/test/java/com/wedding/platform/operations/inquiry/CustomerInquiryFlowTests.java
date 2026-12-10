package com.wedding.platform.operations.inquiry;

import com.jayway.jsonpath.JsonPath;
import com.wedding.platform.content.collection.persistence.entity.*;
import com.wedding.platform.content.collection.persistence.repository.*;
import com.wedding.platform.content.shared.*;
import com.wedding.platform.operations.inquiry.application.CustomerInquiryService;
import com.wedding.platform.operations.inquiry.persistence.entity.*;
import com.wedding.platform.operations.inquiry.persistence.repository.*;
import com.wedding.platform.operations.inquiry.web.CustomerInquiryDtos;
import com.wedding.platform.operations.site.application.ServiceCatalogService;
import com.wedding.platform.operations.site.web.ServiceCatalogDtos;
import com.wedding.platform.platform.security.JwtService;
import com.wedding.platform.system.account.persistence.entity.SystemUser;
import com.wedding.platform.system.account.persistence.repository.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")
class CustomerInquiryFlowTests {
    @Autowired MockMvc mvc;
    @Autowired SystemUserRepository users;
    @Autowired SystemRoleRepository roles;
    @Autowired JwtService tokens;
    @Autowired ConsultationLeadRepository leads;
    @Autowired InquiryCustomerEventRepository events;
    @Autowired CustomerInquiryService service;
    @Autowired ContentCategoryRepository categories;
    @Autowired WorkCollectionRepository works;
    @Autowired JdbcTemplate jdbc;
    @Autowired tools.jackson.databind.ObjectMapper mapper;
    @MockitoBean ServiceCatalogService catalog;
    static AtomicInteger counter=new AtomicInteger(500);
    SystemUser customer,other,admin,operator,creator;
    String customerToken,adminToken;
    WorkCollection work;

    @BeforeEach void setup() {
        customer=user("CUSTOMER"); other=user("CUSTOMER"); admin=user("ADMIN"); operator=user("ADMIN"); creator=user("CREATOR");
        customerToken=token(customer,true); adminToken=token(admin,true);
        when(catalog.publicGroups()).thenReturn(List.of(new ServiceCatalogDtos.Group("test-group","Services","","Description",true,List.of(),
                List.of(new ServiceCatalogDtos.Item("stage","Stage service",InquiryActivityType.WEDDING,true)))));
        var category=new ContentCategory(); category.setName("Inquiry reference "+UUID.randomUUID()); category.setStatus("ACTIVE");
        category.setSortOrder(0);category.setCreatedBy(admin.getId());category.setUpdatedBy(admin.getId());categories.saveAndFlush(category);
        work=new WorkCollection();work.setTitle("Original reference");work.setCategoryId(category.getId());
        work.setVisibility(ContentVisibility.PUBLIC);work.setReviewStatus(ReviewStatus.APPROVED);work.setPublishStatus(PublishStatus.PUBLISHED);
        work.setSortOrder(0);work.setFeatured(false);work.setPinned(false);work.setCreatedBy(admin.getId());work.setUpdatedBy(admin.getId());works.saveAndFlush(work);
    }

    @Test void customerSubmissionIsIndependentOfPaymentAndSnapshotsReferencesAndDeduplicates() throws Exception {
        String request=body("snapshot-request-0001","期待".repeat(1500),List.of(work.getId()));
        String created=postInquiry(request,customerToken);
        long id=((Number)JsonPath.read(created,"$.id")).longValue();
        assertEquals("期待".repeat(1500),JsonPath.read(created,"$.requirements"));
        assertEquals("Original reference",JsonPath.read(created,"$.references[0].title"));
        assertEquals("NEW",JsonPath.read(created,"$.followStatus"));
        assertEquals(1,((List<?>)JsonPath.read(created,"$.history")).size());
        work.setTitle("Renamed");work.setPublishStatus(PublishStatus.OFFLINE);works.saveAndFlush(work);
        when(catalog.publicGroups()).thenReturn(List.of());
        assertEquals(id,((Number)JsonPath.read(postInquiry(request,customerToken),"$.id")).longValue());
        assertEquals(1,events.findAllByInquiryIdOrderByCreatedAtAscIdAsc(id).size());
        mvc.perform(post("/api/customer/inquiries").header("Authorization",customerToken).contentType(MediaType.APPLICATION_JSON)
                        .content(body("snapshot-request-0001","different",List.of(work.getId()))))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("REQUEST_CONFLICT"));
        mvc.perform(get("/api/customer/inquiries/{id}",id).header("Authorization",customerToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.serviceLabel").value("Stage service"))
                .andExpect(jsonPath("$.references[0].title").value("Original reference"));
        mvc.perform(post("/api/customer/inquiries").header("Authorization",customerToken).contentType(MediaType.APPLICATION_JSON)
                        .content(body("missing-service-0001","",List.of())))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("SERVICE_UNAVAILABLE"));
    }

    @Test void customerOwnershipPermissionsDeletedAndDisabledAccountsAreEnforced() throws Exception {
        long id=id(postInquiry(body("ownership-request-001","private request",List.of()),customerToken));
        for(String path:List.of("/api/customer/inquiries","/api/customer/inquiries/"+id)) {
            mvc.perform(get(path)).andExpect(status().isUnauthorized());
            mvc.perform(get(path).header("Authorization",token(creator,true))).andExpect(status().isForbidden());
            mvc.perform(get(path).header("Authorization",adminToken)).andExpect(status().isForbidden());
        }
        mvc.perform(get("/api/customer/inquiries/{id}",id).header("Authorization",token(other,true)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/customer/inquiries").header("Authorization",token(other,true)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        var lead=leads.findById(id).orElseThrow();lead.setDeleted(true);leads.saveAndFlush(lead);
        mvc.perform(get("/api/customer/inquiries/{id}",id).header("Authorization",customerToken)).andExpect(status().isNotFound());
        customer.setAccountStatus("DISABLED");users.saveAndFlush(customer);
        mvc.perform(get("/api/customer/inquiries").header("Authorization",customerToken)).andExpect(status().isUnauthorized());
    }

    @Test void invalidServicesAndReferencesAndMalformedRequestsNeverCreateLeads() throws Exception {
        for(ContentVisibility visibility:List.of(ContentVisibility.HIDDEN,ContentVisibility.PASSWORD)) {
            work.setVisibility(visibility);work=works.saveAndFlush(work);
            mvc.perform(post("/api/customer/inquiries").header("Authorization",customerToken).contentType(MediaType.APPLICATION_JSON)
                            .content(body("invalid-reference-001","",List.of(work.getId()))))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("REFERENCE_UNAVAILABLE"));
        }
        work.setVisibility(ContentVisibility.PUBLIC);work.setReviewStatus(ReviewStatus.PENDING);works.saveAndFlush(work);
        mvc.perform(post("/api/customer/inquiries").header("Authorization",customerToken).contentType(MediaType.APPLICATION_JSON)
                        .content(body("invalid-reference-001","",List.of(work.getId()))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("REFERENCE_UNAVAILABLE"));
        mvc.perform(post("/api/customer/inquiries").header("Authorization",customerToken).contentType(MediaType.APPLICATION_JSON)
                        .content(body("duplicate-reference-1","",List.of(work.getId(),work.getId()))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REFERENCES"));
        mvc.perform(post("/api/customer/inquiries").header("Authorization",customerToken).contentType(MediaType.APPLICATION_JSON)
                        .content(body("short","",List.of())))
                .andExpect(status().isBadRequest());
        assertEquals(0,leads.findAllByCustomerIdAndDeletedFalse(customer.getId(),org.springframework.data.domain.PageRequest.of(0,20)).getTotalElements());
    }

    @Test void customerDatesAllowNullAndShanghaiTodayButRejectYesterday() throws Exception {
        var today=LocalDate.now(ZoneId.of("Asia/Shanghai"));
        String yesterday=body("past-date-request-001","",List.of()).replace("\"eventDate\":null","\"eventDate\":\""+today.minusDays(1)+"\"");
        mvc.perform(post("/api/customer/inquiries").header("Authorization",customerToken).contentType(MediaType.APPLICATION_JSON).content(yesterday))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        long existing=id(postInquiry(body("today-date-request-001","",List.of()).replace("\"eventDate\":null","\"eventDate\":\""+today+"\""),customerToken));
        // Simulate a request committed on a previous day; recovering it must precede current-date validation.
        var historical=new CustomerInquiryDtos.Create("today-date-request-001","stage","Customer","13800000000",today.minusDays(1),"","",List.of());
        var saved=leads.findById(existing).orElseThrow();saved.setWeddingDate(today.minusDays(1));
        saved.setClientRequestHash(HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                .digest(mapper.writeValueAsString(historical).getBytes(java.nio.charset.StandardCharsets.UTF_8))));
        leads.saveAndFlush(saved);
        assertEquals(existing,id(postInquiry(mapper.writeValueAsString(historical),customerToken)));
    }

    @Test void simultaneousSubmissionsProduceOneLeadAndOnePublicEvent() throws Exception {
        var request=new CustomerInquiryDtos.Create("concurrent-request-001","stage","Customer","13800000000",null,"","",List.of(work.getId()));
        var executor=Executors.newFixedThreadPool(2);var gate=new CountDownLatch(1);
        try {
            Callable<CustomerInquiryDtos.Inquiry> action=()->{gate.await();return service.create(customer.getId(),request,"test");};
            var a=executor.submit(action);var b=executor.submit(action);gate.countDown();
            var first=a.get(20,TimeUnit.SECONDS);var second=b.get(20,TimeUnit.SECONDS);
            assertEquals(first.id(),second.id());
            assertEquals(1,events.findAllByInquiryIdOrderByCreatedAtAscIdAsc(first.id()).size());
            assertEquals(1,leads.findAllByCustomerIdAndDeletedFalse(customer.getId(),org.springframework.data.domain.PageRequest.of(0,20)).getTotalElements());
        } finally {executor.shutdownNow();}
    }

    @Test @Disabled("预约/咨询/创作者功能已下线，权限已清理") void workflowKeepsOwnerStableAndPublishesOnlyExplicitMessagesWithOptimisticVersioning() throws Exception {
        long id=id(postInquiry(body("workflow-request-001","Please call",List.of()),customerToken));
        var lead=leads.findById(id).orElseThrow();
        String result=workflow(id,lead.getVersion(),admin.getId(),"FOLLOWING","internal secret","Arrange a call",Instant.now().plusSeconds(3600),"We will discuss your plans",adminToken,200);
        long version=((Number)JsonPath.read(result,"$.version")).longValue();
        workflow(id,lead.getVersion(),admin.getId(),"FOLLOWING","stale","Call",Instant.now().plusSeconds(7200),"stale",adminToken,409);
        mvc.perform(put("/api/admin/inquiries/{id}",id).header("Authorization",token(operator,true)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":"+version+",\"followStatus\":\"FOLLOWING\",\"followNote\":\"another internal secret\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INQUIRY_WORKFLOW_REQUIRED"));
        mvc.perform(put("/api/admin/inquiries/{id}",id).header("Authorization",adminToken).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":"+version+",\"followStatus\":\"COMPLETED\",\"followNote\":\"not public\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INQUIRY_WORKFLOW_REQUIRED"));
        lead=leads.findById(id).orElseThrow();
        mvc.perform(put("/api/admin/inquiries/{id}/site-visit",id).header("Authorization",token(operator,true)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":"+lead.getVersion()+",\"status\":\"REQUESTED\",\"note\":\"site internal secret\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.assignedAdminId").value(admin.getId()));
        String customerJson=mvc.perform(get("/api/customer/inquiries/{id}",id).header("Authorization",customerToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.customerMessage").value("We will discuss your plans"))
                .andExpect(jsonPath("$.followNote").doesNotExist()).andExpect(jsonPath("$.assignedAdminId").doesNotExist())
                .andExpect(jsonPath("$.nextAction").doesNotExist()).andExpect(jsonPath("$.siteVisitNote").doesNotExist())
                .andExpect(jsonPath("$.history.length()").value(2)).andReturn().getResponse().getContentAsString();
        assertFalse(customerJson.contains("internal secret"));
        lead=leads.findById(id).orElseThrow();
        workflow(id,lead.getVersion(),admin.getId(),"COMPLETED","internal closure","ignored",Instant.now().plusSeconds(3600),"Completed as agreed",adminToken,200);
        lead=leads.findById(id).orElseThrow();assertNull(lead.getNextFollowUpAt());assertNull(lead.getNextAction());
        assertEquals(3,events.findAllByInquiryIdOrderByCreatedAtAscIdAsc(id).size());
        mvc.perform(get("/api/customer/inquiries").header("Authorization",customerToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].history.length()").value(0))
                .andExpect(jsonPath("$.content[0].followNote").doesNotExist());
    }

    @Test @Disabled("预约/咨询/创作者功能已下线，权限已清理") void workflowRequiresPlanAndAssigneeAndPublicMessageAndAdminPermission() throws Exception {
        long id=id(postInquiry(body("invalid-workflow-001","",List.of()),customerToken));long v=leads.findById(id).orElseThrow().getVersion();
        workflow(id,v,null,"NEW","","",Instant.now().minusSeconds(1),"",adminToken,400);
        workflow(id,v,null,"CONTACTED","","Call",Instant.now().plusSeconds(3600),"Public",adminToken,400);
        workflow(id,v,admin.getId(),"CONTACTED","","",Instant.now().plusSeconds(3600),"Public",adminToken,400);
        workflow(id,v,admin.getId(),"CONTACTED","","Call",Instant.now().minusSeconds(1),"Public",adminToken,400);
        workflow(id,v,admin.getId(),"CONTACTED","","Call",Instant.now().plusSeconds(3600),"",adminToken,400);
        workflow(id,v,creator.getId(),"CONTACTED","","Call",Instant.now().plusSeconds(3600),"Public",adminToken,400);
        workflow(id,v,admin.getId(),"COMPLETED","","",null,"",adminToken,400);
        workflow(id,v,null,"NEW","","",null,"",token(admin,false),403);
        mvc.perform(get("/api/admin/inquiries/assignees")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/inquiries/assignees").header("Authorization",customerToken)).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/inquiries/assignees").header("Authorization",token(admin,false))).andExpect(status().isForbidden());
        String assignees=mvc.perform(get("/api/admin/inquiries/assignees").header("Authorization",adminToken)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertTrue(assignees.contains("\"id\":"+admin.getId()+","));assertFalse(assignees.contains("\"id\":"+creator.getId()+","));
    }

    @Test void legacyAnonymousFollowupRemainsCompatibleAndDoesNotReplaceOwnerOrPublishInternalNotes() throws Exception {
        var lead=new ConsultationLead();lead.setReferenceCode("LEGACY"+UUID.randomUUID().toString().replace("-","").substring(0,20));
        lead.setName("Legacy");lead.setContact("legacy-contact");lead.setServiceNeeds("Flowers");lead.setSource("WEBSITE");
        lead.setFollowStatus(InquiryFollowStatus.NEW);lead.setAssignedAdminId(admin.getId());lead.setNextAction("Existing plan");
        lead.setNextFollowUpAt(Instant.now().plusSeconds(3600));lead=leads.saveAndFlush(lead);
        mvc.perform(put("/api/admin/inquiries/{id}",lead.getId()).header("Authorization",token(operator,true)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":"+lead.getVersion()+",\"followStatus\":\"COMPLETED\",\"followNote\":\"legacy internal note\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.assignedAdminId").value(admin.getId()))
                .andExpect(jsonPath("$.nextAction").doesNotExist()).andExpect(jsonPath("$.nextFollowUpAt").doesNotExist());
        assertEquals(0,events.findAllByInquiryIdOrderByCreatedAtAscIdAsc(lead.getId()).size());
    }

    @Test void overdueAndMineFiltersExcludeTerminalAndRespectExistingKeyword() throws Exception {
        long id=id(postInquiry(body("overdue-inquiry-0001","",List.of()),customerToken));
        var lead=leads.findById(id).orElseThrow();lead.setAssignedAdminId(admin.getId());lead.setNextFollowUpAt(Instant.now().minusSeconds(60));lead.setFollowStatus(InquiryFollowStatus.FOLLOWING);lead=leads.saveAndFlush(lead);
        mvc.perform(get("/api/admin/inquiries").header("Authorization",adminToken).param("mine","true").param("overdue","true").param("keyword",lead.getReferenceCode()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get("/api/admin/inquiries").header("Authorization",token(operator,true)).param("mine","true").param("overdue","true").param("keyword",lead.getReferenceCode()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        lead.setFollowStatus(InquiryFollowStatus.COMPLETED);leads.saveAndFlush(lead);
        mvc.perform(get("/api/admin/inquiries").header("Authorization",adminToken).param("mine","true").param("keyword",lead.getReferenceCode()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/admin/inquiries").header("Authorization",adminToken).param("overdue","true").param("keyword",lead.getReferenceCode()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
    }

    private String workflow(long id,long version,Long owner,String status,String note,String next,Instant at,String message,String token,int expected) throws Exception {
        String json="{\"version\":"+version+",\"assignedAdminId\":"+owner+",\"followStatus\":\""+status+"\",\"followNote\":\""+note+"\",\"nextAction\":\""+next+"\",\"nextFollowUpAt\":"+(at==null?"null":"\""+at+"\"")+",\"customerMessage\":\""+message+"\"}";
        return mvc.perform(put("/api/admin/inquiries/{id}/workflow",id).header("Authorization",token).contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().is(expected)).andReturn().getResponse().getContentAsString();
    }
    private String body(String request,String requirements,List<Long> refs){return "{\"requestId\":\""+request+"\",\"serviceId\":\"stage\",\"contactName\":\"Customer\",\"contactPhone\":\"13800000000\",\"eventDate\":null,\"locationText\":\"\",\"requirements\":\""+requirements+"\",\"referenceIds\":"+refs+"}";}
    private String postInquiry(String body,String token)throws Exception{return mvc.perform(post("/api/customer/inquiries").header("Authorization",token).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();}
    private long id(String json){return ((Number)JsonPath.read(json,"$.id")).longValue();}
    private SystemUser user(String role){var u=new SystemUser();u.setMobile("1370000"+counter.incrementAndGet());u.setPasswordHash("unused");u.setDisplayName(role+counter.get());u.setAccountType(role);u.setAccountStatus("ACTIVE");u.setDeleted(false);u.setMustChangePassword(false);u.setProfileCompleted(true);u.setRoles(new HashSet<>(Set.of(roles.findByCodeAndStatus(role,"ACTIVE").orElseThrow())));return users.saveAndFlush(u);}
    private String token(SystemUser user,boolean permission){return "Bearer "+tokens.issue(user,permission?List.of("/operations/inquiries"):List.of()).value();}
}
