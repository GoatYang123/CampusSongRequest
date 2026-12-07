package campus.melody;

import campus.melody.service.SongService;
import campus.melody.web.AuthSupport;
import campus.melody.web.BusinessException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CampusMelodyIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired SongService songService;

    @BeforeEach
    void cleanDatabase() {
        jdbc.update("DELETE FROM song_votes");
        jdbc.update("DELETE FROM operation_logs");
        jdbc.update("DELETE FROM song_requests");
        jdbc.update("UPDATE app_settings SET requests_open = TRUE, votes_open = TRUE WHERE id = 1");
    }

    @Test
    void onlyStudentsInTxtCanLogin() throws Exception {
        mvc.perform(post("/api/auth/student/login")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"名单外学生\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));

        Login login = login("张三");
        assertThat(login.session.getAttribute(AuthSupport.STUDENT_HASH).toString()).hasSize(64);
        assertThat(login.session.getAttribute(AuthSupport.STUDENT_NAME)).isEqualTo("张三");
    }

    @Test
    void oneStudentCanSubmitOnlyOnceEvenAfterLogoutAndLogin() throws Exception {
        Login login = login("张三");
        long id = submit(login, "晴天", "周杰伦");
        assertThat(id).isPositive();
        mvc.perform(get("/api/songs").param("filter", "pending").session(login.session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isEmpty());
        review(id, "APPROVED");
        mvc.perform(get("/api/songs").param("filter", "pending").session(login.session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].songName").value("晴天"))
                .andExpect(jsonPath("$.data[0].requesterName").value("张*"))
                .andExpect(jsonPath("$.data[0].reviewStatus").value("APPROVED"));
        mvc.perform(get("/api/songs").param("filter", "played").session(login.session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isEmpty());
        submitExpectingConflict(login, "七里香", "周杰伦");

        mvc.perform(post("/api/auth/logout").session(login.session)
                        .header("X-CSRF-Token", login.csrf))
                .andExpect(status().isOk());
        Login again = login("张三");
        submitExpectingConflict(again, "稻香", "周杰伦");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM song_requests", Long.class)).isEqualTo(1);
    }

    @Test
    void studentCanToggleOneVotePerSong() throws Exception {
        Login requester = login("张三");
        long songId = submit(requester, "夜空中最亮的星", "逃跑计划");
        review(songId, "APPROVED");
        Login voter = login("李四");

        mvc.perform(post("/api/songs/{id}/vote", songId).session(voter.session)
                        .header("X-CSRF-Token", voter.csrf))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.voted").value(true))
                .andExpect(jsonPath("$.data.votes").value(1));
        mvc.perform(post("/api/songs/{id}/vote", songId).session(voter.session)
                        .header("X-CSRF-Token", voter.csrf))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.voted").value(false))
                .andExpect(jsonPath("$.data.votes").value(0));
    }

    @Test
    void pendingAndRejectedSongsStayPrivateUntilApproved() throws Exception {
        Login requester = login("张三");
        long songId = submit(requester, "审核测试歌曲", "测试歌手");
        mvc.perform(get("/api/songs").param("filter", "all").session(requester.session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isEmpty());

        Login voter = login("李四");
        mvc.perform(post("/api/songs/{id}/vote", songId).session(voter.session)
                        .header("X-CSRF-Token", voter.csrf))
                .andExpect(status().isBadRequest());

        review(songId, "REJECTED");
        mvc.perform(get("/api/songs").param("filter", "all").session(requester.session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isEmpty());
        Login admin = adminLogin();
        mvc.perform(get("/api/admin/songs").param("filter", "rejected").session(admin.session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].requesterName").value("张三"))
                .andExpect(jsonPath("$.data[0].reviewStatus").value("REJECTED"));

        review(songId, "APPROVED");
        mvc.perform(get("/api/songs").param("filter", "pending").session(requester.session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].songName").value("审核测试歌曲"));
    }

    @Test
    void studentCannotAccessAdminApisAndMutationsRequireCsrf() throws Exception {
        Login login = login("张三");
        mvc.perform(get("/api/admin/songs").session(login.session))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/songs").session(login.session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"songName\":\"晴天\",\"artist\":\"周杰伦\",\"message\":\"\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminTxtBatchImportSkipsDuplicates() throws Exception {
        Login admin = adminLogin();
        MockMultipartFile file = new MockMultipartFile("file", "students.txt", "text/plain",
                "\uFEFF张三\n张三\n".getBytes(java.nio.charset.StandardCharsets.UTF_8));

        mvc.perform(multipart("/api/admin/students/batch").file(file).session(admin.session)
                        .header("X-CSRF-Token", admin.csrf))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.addedCount").value(0))
                .andExpect(jsonPath("$.data.duplicateCount").value(2))
                .andExpect(jsonPath("$.data.studentCount").isNumber());
    }

    @Test
    void concurrentSubmissionsAreStoppedByDatabaseUniqueConstraint() throws Exception {
        int threads = 12;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<String>> results = new ArrayList<>();
        try {
            for (int i = 0; i < threads; i++) {
                results.add(executor.submit(() -> {
                    ready.countDown();
                    start.await(5, TimeUnit.SECONDS);
                    try {
                        songService.submit("same-student-hash", "张三", "同一学生并发点歌", "歌手", "测试");
                        return "created";
                    } catch (BusinessException ex) {
                        return ex.getMessage();
                    }
                }));
            }
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            long created = 0;
            long conflicts = 0;
            for (Future<String> result : results) {
                String value = result.get(15, TimeUnit.SECONDS);
                if (value.equals("created")) created++;
                if (value.contains("仅可点歌一次")) conflicts++;
            }
            assertThat(created).isEqualTo(1);
            assertThat(conflicts).isEqualTo(threads - 1);
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM song_requests", Long.class)).isEqualTo(1);
        } finally {
            executor.shutdownNow();
        }
    }

    private Login login(String name) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/student/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(java.util.Map.of("name", name))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("student"))
                .andReturn();
        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        String csrf = session.getAttribute(AuthSupport.CSRF_TOKEN).toString();
        return new Login(session, csrf);
    }

    private Login adminLogin() throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/admin/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(java.util.Map.of(
                                "username", "admin", "password", "test-password"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("admin"))
                .andReturn();
        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        return new Login(session, session.getAttribute(AuthSupport.CSRF_TOKEN).toString());
    }

    private void review(long songId, String reviewStatus) throws Exception {
        Login admin = adminLogin();
        mvc.perform(patch("/api/admin/songs/{id}/review", songId).session(admin.session)
                        .header("X-CSRF-Token", admin.csrf)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(java.util.Map.of("status", reviewStatus))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.reviewStatus").value(reviewStatus));
    }

    private long submit(Login login, String song, String artist) throws Exception {
        MvcResult result = mvc.perform(post("/api/songs").session(login.session)
                        .header("X-CSRF-Token", login.csrf)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(java.util.Map.of(
                                "songName", song, "artist", artist, "message", "测试祝福"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        return body.path("data").path("id").asLong();
    }

    private void submitExpectingConflict(Login login, String song, String artist) throws Exception {
        mvc.perform(post("/api/songs").session(login.session)
                        .header("X-CSRF-Token", login.csrf)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(java.util.Map.of(
                                "songName", song, "artist", artist, "message", "重复提交"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("你已经提交过歌曲，每位学生仅可点歌一次"));
    }

    private record Login(MockHttpSession session, String csrf) {
    }
}
