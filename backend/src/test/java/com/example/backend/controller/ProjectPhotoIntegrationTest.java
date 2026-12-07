package com.example.backend.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.Filter;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import com.example.backend.TestJwtProperties;

@SpringBootTest
@Transactional
class ProjectPhotoIntegrationTest extends TestJwtProperties {

    private static final byte[] PNG_HEADER = {
            (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A
    };

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private FilterChainProxy springSecurityFilterChain;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .addFilters((Filter) springSecurityFilterChain)
                .build();
    }

    @Test
    void uploadsRetrievesAndDeletesAnOwnedReferencePhoto() throws Exception {
        RegisteredUser owner = registerUser();
        RegisteredUser otherUser = registerUser();
        String projectId = createProject(owner);
        MockMultipartFile image = new MockMultipartFile(
                "file",
                "reference.png",
                MediaType.IMAGE_PNG_VALUE,
                PNG_HEADER);

        String response = mockMvc.perform(multipart("/api/projects/{projectId}/photos", projectId)
                        .file(image)
                        .header("Authorization", bearer(owner.accessToken())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imageType").value("reference"))
                .andExpect(jsonPath("$.originalFilename").value("reference.png"))
                .andExpect(jsonPath("$.contentType").value(MediaType.IMAGE_PNG_VALUE))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String photoId = JsonPath.read(response, "$.id");

        mockMvc.perform(get("/api/projects/{projectId}/photos/{photoId}/content", projectId, photoId)
                        .header("Authorization", bearer(owner.accessToken())))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andExpect(content().bytes(PNG_HEADER));
        mockMvc.perform(get("/api/projects/{projectId}/photos/{photoId}/content", projectId, photoId)
                        .header("Authorization", bearer(otherUser.accessToken())))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/projects/{projectId}/photos/{photoId}", projectId, photoId)
                        .header("Authorization", bearer(owner.accessToken())))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/projects/{projectId}/photos/{photoId}/content", projectId, photoId)
                        .header("Authorization", bearer(owner.accessToken())))
                .andExpect(status().isNotFound());
    }

    @Test
    void rejectsUnsupportedImageDataAndRequiresAuthentication() throws Exception {
        RegisteredUser owner = registerUser();
        String projectId = createProject(owner);
        MockMultipartFile invalidImage = new MockMultipartFile(
                "file",
                "image.png",
                MediaType.IMAGE_PNG_VALUE,
                "not an image".getBytes(java.nio.charset.StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/api/projects/{projectId}/photos", projectId)
                        .file(invalidImage)
                        .header("Authorization", bearer(owner.accessToken())))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/projects/{projectId}/photos", projectId))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void managesProgressPhotosAndProjectCoverThroughOwnedEndpoints() throws Exception {
        RegisteredUser owner = registerUser();
        RegisteredUser otherUser = registerUser();
        String projectId = createProject(owner);
        String stepId = createStep(owner, projectId);

        String referenceResponse = mockMvc.perform(multipart("/api/projects/{projectId}/photos", projectId)
                        .file(new MockMultipartFile("file", "reference.png", "image/png", PNG_HEADER))
                        .header("Authorization", bearer(owner.accessToken())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imageType").value("reference"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String referencePhotoId = JsonPath.read(referenceResponse, "$.id");

        String progressResponse = mockMvc.perform(multipart(
                                "/api/projects/{projectId}/photos",
                                projectId)
                        .file(new MockMultipartFile("file", "progress.png", "image/png", PNG_HEADER))
                        .param("stepId", stepId)
                        .header("Authorization", bearer(owner.accessToken())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imageType").value("progress"))
                .andExpect(jsonPath("$.projectStepId").value(stepId))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String progressPhotoId = JsonPath.read(progressResponse, "$.id");

        mockMvc.perform(get("/api/projects/{projectId}/photos", projectId)
                        .param("stepId", stepId)
                        .header("Authorization", bearer(owner.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(progressPhotoId));
        mockMvc.perform(get("/api/projects/{projectId}/photos/{photoId}/content", projectId, progressPhotoId)
                        .header("Authorization", bearer(otherUser.accessToken())))
                .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/projects/{projectId}/cover", projectId)
                        .header("Authorization", bearer(owner.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"photoId\":\"" + referencePhotoId + "\"}"))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/projects/{projectId}/cover", projectId)
                        .header("Authorization", bearer(owner.accessToken())))
                .andExpect(status().isOk())
                .andExpect(content().bytes(PNG_HEADER));
        mockMvc.perform(get("/api/projects/{projectId}/cover", projectId)
                        .header("Authorization", bearer(otherUser.accessToken())))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/projects/{projectId}/cover", projectId)
                        .header("Authorization", bearer(owner.accessToken())))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/projects/{projectId}/cover", projectId)
                        .header("Authorization", bearer(owner.accessToken())))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/projects/{projectId}/photos/{photoId}", projectId, progressPhotoId)
                        .header("Authorization", bearer(owner.accessToken())))
                .andExpect(status().isNoContent());
    }

    private String createProject(RegisteredUser user) throws Exception {
        String response = mockMvc.perform(post("/api/projects")
                        .header("Authorization", bearer(user.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Storage test\",\"subject\":\"Miniature\"}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(response, "$.id");
    }

    private String createStep(RegisteredUser user, String projectId) throws Exception {
        String response = mockMvc.perform(post("/api/projects/{projectId}/steps", projectId)
                        .header("Authorization", bearer(user.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Basecoat\",\"instructions\":\"Apply paint.\"}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(response, "$.id");
    }

    private RegisteredUser registerUser() throws Exception {
        String email = UUID.randomUUID() + "@example.com";
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"storage-test-password\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        String response = result.getResponse().getContentAsString();
        return new RegisteredUser(JsonPath.read(response, "$.accessToken"));
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private record RegisteredUser(String accessToken) {
    }
}
