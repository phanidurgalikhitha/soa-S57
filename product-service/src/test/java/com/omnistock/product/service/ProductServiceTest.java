package com.omnistock.product.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.omnistock.product.entity.Product;
import com.omnistock.product.exception.ResourceNotFoundException;
import com.omnistock.product.repository.ProductRepository;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;

    @InjectMocks
    private ProductService productService;

    private Product sample() {
        return new Product(1L, "Keyboard", "Mechanical", 59.99, 10);
    }

    @Test
    void addProductSavesAndReturnsProduct() {
        Product product = sample();
        when(productRepository.save(product)).thenReturn(product);

        assertSame(product, productService.addProduct(product));
    }

    @Test
    void getAllProductsReturnsList() {
        when(productRepository.findAll()).thenReturn(List.of(sample()));

        assertEquals(1, productService.getAllProducts().size());
    }

    @Test
    void getProductByIdReturnsProduct() {
        when(productRepository.findById(1L)).thenReturn(Optional.of(sample()));

        assertEquals("Keyboard", productService.getProductById(1L).getName());
    }

    @Test
    void getProductByIdThrowsWhenMissing() {
        when(productRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> productService.getProductById(99L));
    }

    @Test
    void updateProductChangesFields() {
        Product existing = sample();
        when(productRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(productRepository.save(existing)).thenReturn(existing);

        Product update = new Product(null, "Keyboard Pro", "RGB", 89.0, 5);
        Product result = productService.updateProduct(1L, update);

        assertEquals("Keyboard Pro", result.getName());
        assertEquals(89.0, result.getPrice());
        assertEquals(5, result.getQuantity());
    }

    @Test
    void updateProductThrowsWhenMissing() {
        when(productRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> productService.updateProduct(99L, sample()));

        verify(productRepository, never()).save(any());
    }

    @Test
    void deleteProductRemovesExistingProduct() {
        when(productRepository.existsById(1L)).thenReturn(true);

        productService.deleteProduct(1L);

        verify(productRepository).deleteById(1L);
    }

    @Test
    void deleteProductThrowsWhenMissing() {
        when(productRepository.existsById(99L)).thenReturn(false);

        assertThrows(ResourceNotFoundException.class,
                () -> productService.deleteProduct(99L));

        verify(productRepository, never()).deleteById(any());
    }
}
