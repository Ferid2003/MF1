package farid.aghazada.song_service.Integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import farid.aghazada.song_service.TestSecurityConfig;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Controller + service + JPA against a real Postgres. */
@SpringBootTest(properties = {
        "eureka.client.enabled=false",
        // not create-drop: the drop runs at JVM exit, after Testcontainers stopped Postgres -> 30s hang
        "spring.jpa.hibernate.ddl-auto=create"
})
@AutoConfigureMockMvc
@Testcontainers
class SongApiIntegrationTest {

    @Container
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @DynamicPropertySource
    static void db(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", postgres::getJdbcUrl);
        r.add("spring.datasource.username", postgres::getUsername);
        r.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    MockMvc mvc;

    private ResultActions perform(MockHttpServletRequestBuilder req) throws Exception {
        return mvc.perform(req.header("Authorization", TestSecurityConfig.BEARER));
    }

    private static String song(int id, String duration) {
        return """
                {"id":%d,"name":"Song","artist":"Artist","album":"Album","duration":"%s","year":"2020"}"""
                .formatted(id, duration);
    }

    @Test
    void createGetDelete_roundTripsThroughDatabase() throws Exception {
        perform(post("/songs").contentType(MediaType.APPLICATION_JSON).content(song(1, "03:45")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));

        perform(get("/songs/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Song"));

        perform(delete("/songs").param("id", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ids[0]").value(1));

        perform(get("/songs/1")).andExpect(status().isNotFound());
    }

    @Test
    void create_duplicateId_returns409() throws Exception {
        perform(post("/songs").contentType(MediaType.APPLICATION_JSON).content(song(2, "03:45")))
                .andExpect(status().isOk());
        perform(post("/songs").contentType(MediaType.APPLICATION_JSON).content(song(2, "03:45")))
                .andExpect(status().isConflict());
    }

    @Test
    void create_invalidDuration_returns400() throws Exception {
        perform(post("/songs").contentType(MediaType.APPLICATION_JSON).content(song(3, "3:45")))
                .andExpect(status().isBadRequest());
    }
}
