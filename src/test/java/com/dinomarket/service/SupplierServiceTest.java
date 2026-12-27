package com.dinomarket.service;

import com.dinomarket.exception.SupplierUnavailableException;
import com.dinomarket.model.Category;
import com.dinomarket.model.Product;
import com.dinomarket.model.VatRate;
import com.dinomarket.repository.CategoryRepository;
import com.dinomarket.repository.ProductRepository;
import com.dinomarket.supplier.SupplierClient;
import com.dinomarket.supplier.SupplierProduct;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Unit тестови за увозот: клиентот кон надворешното API и базата се Mockito mock објекти. */
@ExtendWith(MockitoExtension.class)
@DisplayName("SupplierService: увоз на производи од добавувач")
class SupplierServiceTest {

    @Mock
    private SupplierClient supplierClient;
    @Mock
    private ProductRepository productRepository;
    @Mock
    private CategoryRepository categoryRepository;
    @InjectMocks
    private SupplierService supplierService;

    private final Category sport = new Category("Спорт", null);

    @BeforeEach
    void setUp() {
        lenient().when(productRepository.save(any())).thenAnswer(call -> call.getArgument(0));
        lenient().when(categoryRepository.findFirstByNameIgnoreCase("Спорт")).thenReturn(Optional.of(sport));
    }

    private static SupplierProduct ball(String sku) {
        return new SupplierProduct(sku, "Топка", "Големина 5", new BigDecimal("1190"), 20, 18, "Спорт");
    }

    @Test
    @DisplayName("Понудата се враќа без запишување во базата")
    void offerIsNotSaved() {
        when(supplierClient.fetchProducts()).thenReturn(List.of(ball("A")));

        assertThat(supplierService.getOffer()).containsExactly(ball("A"));
        verifyNoInteractions(productRepository, categoryRepository);
    }

    @Test
    @DisplayName("Сите полиња се пренесуваат во производот")
    void mapsAllFields() {
        when(supplierClient.fetchProducts()).thenReturn(List.of(ball("A")));

        List<Product> imported = supplierService.importProducts().imported();

        assertThat(imported).singleElement().satisfies(p -> {
            assertThat(p.getSupplierSku()).isEqualTo("A");
            assertThat(p.getName()).isEqualTo("Топка");
            assertThat(p.getDescription()).isEqualTo("Големина 5");
            assertThat(p.getPrice()).isEqualByComparingTo("1190");
            assertThat(p.getStock()).isEqualTo(20);
            assertThat(p.getVatRate()).isEqualTo(VatRate.STANDARD);
            assertThat(p.getCategory()).isSameAs(sport);
            assertThat(p.isService()).isFalse();
        });
        verify(categoryRepository, never()).save(any());
    }

    @Test
    @DisplayName("Непозната категорија се креира како главна")
    void createsMissingCategory() {
        when(supplierClient.fetchProducts()).thenReturn(List.of(
                new SupplierProduct("B", "Книга", null, BigDecimal.TEN, 1, 5, " Книги ")));
        when(categoryRepository.findFirstByNameIgnoreCase("Книги")).thenReturn(Optional.empty());
        when(categoryRepository.save(any())).thenAnswer(call -> call.getArgument(0));

        Category category = supplierService.importProducts().imported().get(0).getCategory();

        assertThat(category.getName()).isEqualTo("Книги");
        assertThat(category.isRoot()).isTrue();
    }

    @Test
    @DisplayName("Веќе увезен производ (ист sku) се прескокнува")
    void skipsExisting() {
        when(supplierClient.fetchProducts()).thenReturn(List.of(ball("OLD"), ball("NEW")));
        when(productRepository.existsBySupplierSku("OLD")).thenReturn(true);
        when(productRepository.existsBySupplierSku("NEW")).thenReturn(false);

        SupplierService.ImportResult result = supplierService.importProducts();

        assertThat(result.skipped()).containsExactly("OLD");
        assertThat(result.imported()).extracting(Product::getSupplierSku).containsExactly("NEW");
        verify(productRepository, times(1)).save(any());
    }

    @ParameterizedTest(name = "sku={0}, име={1}, цена={2}, залиха={3}, ДДВ={4}, категорија={5}")
    @CsvSource({
            ",      Топка, 100,  5, 18, Спорт",
            "X,     '  ',  100,  5, 18, Спорт",
            "X,     Топка,    ,  5, 18, Спорт",
            "X,     Топка,   0,  5, 18, Спорт",
            "X,     Топка,  -1,  5, 18, Спорт",
            "X,     Топка, 100,   , 18, Спорт",
            "X,     Топка, 100, -1, 18, Спорт",
            "X,     Топка, 100,  5,   , Спорт",
            "X,     Топка, 100,  5, 20, Спорт",
            "X,     Топка, 100,  5, 18,"
    })
    @DisplayName("Невалиден производ се одбива, а валидниот до него се увезува")
    void rejectsInvalid(String sku, String name, BigDecimal price, Integer stock, Integer vat, String category) {
        when(supplierClient.fetchProducts()).thenReturn(List.of(
                new SupplierProduct(sku, name, "", price, stock, vat, category), ball("OK")));

        SupplierService.ImportResult result = supplierService.importProducts();

        assertThat(result.rejected()).containsExactly(String.valueOf(sku));
        assertThat(result.imported()).extracting(Product::getSupplierSku).containsExactly("OK");
    }

    @Test
    @DisplayName("Залиха 0 е дозволена: производот се увезува како распродаден")
    void zeroStockIsValid() {
        when(supplierClient.fetchProducts()).thenReturn(List.of(
                new SupplierProduct("Z", "Топка", "", BigDecimal.TEN, 0, 18, "Спорт")));

        assertThat(supplierService.importProducts().imported())
                .singleElement().satisfies(p -> assertThat(p.isInStock()).isFalse());
    }

    @Test
    @DisplayName("Добавувачот не е достапен → исклучок, ништо не се запишува")
    void supplierDown() {
        when(supplierClient.fetchProducts()).thenThrow(new SupplierUnavailableException(null));

        assertThatThrownBy(() -> supplierService.importProducts())
                .isInstanceOf(SupplierUnavailableException.class);
        verifyNoInteractions(productRepository, categoryRepository);
    }
}
