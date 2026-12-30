package tn.esprit.gestionproduits.controllers;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import tn.esprit.gestionproduits.entities.Produit;
import tn.esprit.gestionproduits.exceptions.ProduitNotFoundException;
import tn.esprit.gestionproduits.services.IProduitService;

import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Tests unitaires du controller REST avec MockMvc.
 * Le service est simule (@MockBean) : aucune base de donnees n'est necessaire.
 */
@WebMvcTest(ProduitRestController.class)
class ProduitControllerWebMvcTest {

    @Autowired
    private MockMvc mvc;

    @MockBean
    private IProduitService service;

    private static Produit produit(Long id, String nom, String categorie, double prix, int quantite) {
        Produit p = new Produit(nom, categorie, prix, quantite);
        p.setId(id);
        return p;
    }

    @Test
    void getAllRetourneLaListe() throws Exception {
        when(service.getAll()).thenReturn(List.of(
                produit(1L, "PC Portable Dell Inspiron 15", "Informatique", 2199.0, 12),
                produit(2L, "Casque Bluetooth Sony WH-1000XM5", "Audio", 1099.0, 25)));

        mvc.perform(get("/api/produits"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].nom").value("PC Portable Dell Inspiron 15"))
                .andExpect(jsonPath("$[1].categorie").value("Audio"));
        verify(service).getAll();
        verify(service, never()).getByCategorie(any());
    }

    @Test
    void getAllFiltreParCategorie() throws Exception {
        when(service.getByCategorie("Audio")).thenReturn(List.of(
                produit(2L, "Casque Bluetooth Sony WH-1000XM5", "Audio", 1099.0, 25)));

        mvc.perform(get("/api/produits").param("categorie", "Audio"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].categorie").value("Audio"));
        verify(service).getByCategorie("Audio");
        verify(service, never()).getAll();
    }

    @Test
    void getByIdRetourneLeProduit() throws Exception {
        when(service.getById(1L)).thenReturn(produit(1L, "Clavier mecanique Logitech MX", "Informatique", 349.9, 40));

        mvc.perform(get("/api/produits/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.nom").value("Clavier mecanique Logitech MX"))
                .andExpect(jsonPath("$.prix").value(349.9));
    }

    @Test
    void getByIdInexistantRetourne404() throws Exception {
        when(service.getById(999L)).thenThrow(new ProduitNotFoundException(999L));

        mvc.perform(get("/api/produits/999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void addRetourne201EtLeProduitCree() throws Exception {
        when(service.add(any(Produit.class)))
                .thenReturn(produit(5L, "Ecran Samsung 27 pouces", "Informatique", 799.0, 8));

        mvc.perform(post("/api/produits").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nom\":\"Ecran Samsung 27 pouces\",\"categorie\":\"Informatique\",\"prix\":799.0,\"quantite\":8}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.nom").value("Ecran Samsung 27 pouces"));
        verify(service).add(any(Produit.class));
    }

    @Test
    void addInvalideRetourne400() throws Exception {
        mvc.perform(post("/api/produits").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nom\":\"\",\"prix\":-1,\"quantite\":-3}"))
                .andExpect(status().isBadRequest());
        verify(service, never()).add(any());
    }

    @Test
    void updateRetourneLeProduitModifie() throws Exception {
        when(service.update(eq(1L), any(Produit.class)))
                .thenReturn(produit(1L, "PC Portable Dell Inspiron 15", "Informatique", 1999.0, 10));

        mvc.perform(put("/api/produits/1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nom\":\"PC Portable Dell Inspiron 15\",\"categorie\":\"Informatique\",\"prix\":1999.0,\"quantite\":10}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.prix").value(1999.0))
                .andExpect(jsonPath("$.quantite").value(10));
    }

    @Test
    void updateInexistantRetourne404() throws Exception {
        when(service.update(eq(999L), any(Produit.class))).thenThrow(new ProduitNotFoundException(999L));

        mvc.perform(put("/api/produits/999").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nom\":\"Inconnu\",\"categorie\":\"Divers\",\"prix\":10.0,\"quantite\":1}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateInvalideRetourne400() throws Exception {
        mvc.perform(put("/api/produits/1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nom\":\"\",\"prix\":5}"))
                .andExpect(status().isBadRequest());
        verify(service, never()).update(any(), any());
    }

    @Test
    void deleteRetourne204() throws Exception {
        doNothing().when(service).delete(3L);

        mvc.perform(delete("/api/produits/3"))
                .andExpect(status().isNoContent());
        verify(service).delete(3L);
    }

    @Test
    void deleteInexistantRetourne404() throws Exception {
        doThrow(new ProduitNotFoundException(999L)).when(service).delete(999L);

        mvc.perform(delete("/api/produits/999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void valeurStockRetourneLaValeur() throws Exception {
        when(service.valeurStock()).thenReturn(12345.5);

        mvc.perform(get("/api/produits/stats/valeur-stock"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valeurStock").value(12345.5));
    }
}
