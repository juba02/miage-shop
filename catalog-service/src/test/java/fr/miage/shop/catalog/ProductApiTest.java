package fr.miage.shop.catalog;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

/** Utilise la base H2 en mémoire, comme le service lancé seul. */
@SpringBootTest(properties = { "grpc.server.port=0", "images.dir=build/test-images" })
@AutoConfigureMockMvc
class ProductApiTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void listsAllProducts() throws Exception {
        mvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[0].name").value("Sweat Miage"));
    }

    @Test
    void returnsOneProduct() throws Exception {
        mvc.perform(get("/api/products/2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Gourde inox"))
                .andExpect(jsonPath("$.price").value(18.50))
                .andExpect(jsonPath("$.stock").value(40));
    }

    @Test
    void returns404ForUnknownProduct() throws Exception {
        mvc.perform(get("/api/products/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Produit 999 introuvable"));
    }

    @Test
    void returns400ForInvalidId() throws Exception {
        mvc.perform(get("/api/products/abc")).andExpect(status().isBadRequest());
    }

    @Test
    void returnsTheImageOfAProduct() throws Exception {
        String lastModified = mvc.perform(get("/api/products/1/image"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/svg+xml"))
                .andExpect(header().string("Content-Security-Policy", containsString("default-src 'none'")))
                .andExpect(content().string(containsString("<svg")))
                .andReturn().getResponse().getHeader("Last-Modified");

        // Image inchangée : le navigateur ne la télécharge pas une deuxième fois
        mvc.perform(get("/api/products/1/image").header("If-Modified-Since", lastModified))
                .andExpect(status().isNotModified());
    }

    @Test
    void returns404WhenAProductHasNoImage() throws Exception {
        mvc.perform(get("/api/products/999/image"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Pas d'image pour le produit 999"));
    }

    @Test
    void exposesKubernetesProbes() throws Exception {
        mvc.perform(get("/actuator/health/liveness")).andExpect(status().isOk());
        mvc.perform(get("/actuator/health/readiness")).andExpect(status().isOk());
    }
}
