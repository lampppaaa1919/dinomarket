package com.dinomarket.service;

import com.dinomarket.exception.NotFoundException;
import com.dinomarket.model.Category;
import com.dinomarket.repository.CategoryRepository;
import com.dinomarket.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

/**
 * Unit тестови за CatalogService со JUnit 5 + Mockito: дрво на категории,
 * производи во категорија (вклучително сите подкатегории), пребарување.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("CatalogService: категории и пребарување")
class CatalogServiceTest {

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private ProductRepository productRepository;

    private CatalogService catalogService;

    // Електроника → Лаптопи
    //            → Телефони → Паметни телефони
    private Category electronics;
    private Category laptops;
    private Category phones;
    private Category smartphones;

    @BeforeEach
    void setUp() {
        catalogService = new CatalogService(categoryRepository, productRepository);
        electronics = new Category("Електроника", null);
        laptops = new Category("Лаптопи", electronics);
        phones = new Category("Телефони", electronics);
        smartphones = new Category("Паметни телефони", phones);
    }

    @Test
    @DisplayName("Производи во главна категорија ги вклучуваат сите подкатегории (на сите нивоа)")
    @SuppressWarnings("unchecked")
    void productsIncludeAllDescendants() {
        catalogService.getProductsInCategory(electronics);

        ArgumentCaptor<Collection<Category>> searched = ArgumentCaptor.forClass(Collection.class);
        verify(productRepository).findByCategoryInOrderByName(searched.capture());
        assertThat(searched.getValue()).containsExactlyInAnyOrder(electronics, laptops, phones, smartphones);
    }

    @Test
    @DisplayName("Производи во подкатегорија: само таа и нејзините деца")
    @SuppressWarnings("unchecked")
    void productsInSubcategory() {
        catalogService.getProductsInCategory(phones);

        ArgumentCaptor<Collection<Category>> searched = ArgumentCaptor.forClass(Collection.class);
        verify(productRepository).findByCategoryInOrderByName(searched.capture());
        assertThat(searched.getValue()).containsExactlyInAnyOrder(phones, smartphones);
    }

    @Test
    @DisplayName("Категорија без деца: само самата категорија")
    void leafCategory() {
        assertThat(CatalogService.withDescendants(laptops)).containsExactly(laptops);
    }

    @Test
    @DisplayName("Патека (breadcrumbs) од коренот до категоријата")
    void pathFromRoot() {
        assertThat(catalogService.getPath(smartphones)).containsExactly(electronics, phones, smartphones);
        assertThat(catalogService.getPath(electronics)).containsExactly(electronics);
    }

    @ParameterizedTest(name = "пребарување „{0}“")
    @NullSource
    @ValueSource(strings = {"", "   "})
    @DisplayName("Празно пребарување враќа празна листа без пристап до базата")
    void blankSearch(String text) {
        assertThat(catalogService.search(text)).isEmpty();
        verifyNoInteractions(productRepository);
    }

    @Test
    @DisplayName("Пребарувањето ги отстранува празните места околу текстот")
    void searchTrims() {
        when(productRepository.findByNameContainingIgnoreCaseOrderByName("dino")).thenReturn(List.of());

        catalogService.search("  dino  ");
        verify(productRepository).findByNameContainingIgnoreCaseOrderByName("dino");
    }

    @Test
    @DisplayName("Непостоечка категорија → NotFoundException")
    void unknownCategory() {
        when(categoryRepository.findById(42L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> catalogService.getCategory(42L))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("Категорија");
    }

    @Test
    @DisplayName("Непостоечки производ → NotFoundException")
    void unknownProduct() {
        when(productRepository.findById(42L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> catalogService.getProduct(42L))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("Производ");
    }
}
