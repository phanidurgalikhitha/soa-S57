package com.omnistock.product.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.omnistock.product.entity.Product;
import com.omnistock.product.exception.GlobalExceptionHandler;
import com.omnistock.product.exception.ResourceNotFoundException;
import com.omnistock.product.service.ProductService;

@ExtendWith(MockitoExtension.class)
class ProductControllerTest {

    private static final String VALID_BODY =
            "{\"name\":\"Keyboard\",\"description\":\"Mechanical\",\"price\":59.99,\"quantity\":10}";

    @Mock
    private ProductService productService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new ProductController(productService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void createProductReturns201() throws Exception {
        when(productService.addProduct(any(Product.class)))
                .thenReturn(new Product(1L, "Keyboard", "Mechanical", 59.99, 10));

        mockMvc.perform(post("/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("Keyboard"));
    }

    @Test
    void createProductWithBlankNameReturns400() throws Exception {
        mockMvc.perform(post("/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"price\":10,\"quantity\":1}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(productService);
    }

    @Test
    void createProductWithNegativePriceReturns400() throws Exception {
        mockMvc.perform(post("/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Mouse\",\"price\":-5,\"quantity\":1}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(productService);
    }

    @Test
    void createProductWithMissingPriceReturns400() throws Exception {
        mockMvc.perform(post("/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Mouse\",\"quantity\":1}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getAllReturnsList() throws Exception {
        when(productService.getAllProducts())
                .thenReturn(List.of(new Product(1L, "Keyboard", "Mechanical", 59.99, 10)));

        mockMvc.perform(get("/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getByIdReturnsProduct() throws Exception {
        when(productService.getProductById(1L))
                .thenReturn(new Product(1L, "Keyboard", "Mechanical", 59.99, 10));

        mockMvc.perform(get("/products/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Keyboard"));
    }

    @Test
    void getByIdReturns404WhenMissing() throws Exception {
        when(productService.getProductById(99L))
                .thenThrow(new ResourceNotFoundException("Product not found with id 99"));

        mockMvc.perform(get("/products/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Product not found with id 99"));
    }

    @Test
    void getByNonNumericIdReturns400() throws Exception {
        mockMvc.perform(get("/products/abc"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(productService);
    }

    @Test
    void updateReturnsUpdatedProduct() throws Exception {
        when(productService.updateProduct(any(Long.class), any(Product.class)))
                .thenReturn(new Product(1L, "Keyboard", "Mechanical", 59.99, 10));

        mockMvc.perform(put("/products/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isOk());
    }

    @Test
    void updateReturns404WhenMissing() throws Exception {
        when(productService.updateProduct(any(Long.class), any(Product.class)))
                .thenThrow(new ResourceNotFoundException("Product not found with id 99"));

        mockMvc.perform(put("/products/99")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteReturnsConfirmation() throws Exception {
        mockMvc.perform(delete("/products/1"))
                .andExpect(status().isOk())
                .andExpect(content().string("Product deleted successfully"));
    }

    @Test
    void deleteReturns404WhenMissing() throws Exception {
        org.mockito.Mockito.doThrow(new ResourceNotFoundException("Product not found with id 99"))
                .when(productService).deleteProduct(99L);

        mockMvc.perform(delete("/products/99"))
                .andExpect(status().isNotFound());
    }
}
