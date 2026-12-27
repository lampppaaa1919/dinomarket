package com.dinomarket.service;

import com.dinomarket.model.Category;
import com.dinomarket.model.Product;
import com.dinomarket.model.ProductType;
import com.dinomarket.model.VatRate;
import com.dinomarket.repository.CategoryRepository;
import com.dinomarket.repository.ProductRepository;
import com.dinomarket.supplier.SupplierClient;
import com.dinomarket.supplier.SupplierProduct;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Ги презема производите од надворешното API на добавувачот и ги додава во каталогот,
 * па потоа се продаваат како и сите други производи.
 */
@Service
public class SupplierService {

    private final SupplierClient supplierClient;
    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;

    public SupplierService(SupplierClient supplierClient, ProductRepository productRepository,
                           CategoryRepository categoryRepository) {
        this.supplierClient = supplierClient;
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
    }

    /** Понудата на добавувачот, без зачувување во базата. */
    public List<SupplierProduct> getOffer() {
        return supplierClient.fetchProducts();
    }

    /**
     * Ја увезува понудата. Производ што веќе е увезен (ист sku) се прескокнува, за да не се
     * врати залихата што веќе сме ја продале. Невалиден производ се одбива, а останатите се увезуваат.
     */
    @Transactional
    public ImportResult importProducts() {
        List<Product> imported = new ArrayList<>();
        List<String> skipped = new ArrayList<>();
        List<String> rejected = new ArrayList<>();

        for (SupplierProduct offer : supplierClient.fetchProducts()) {
            Optional<VatRate> vatRate = vatRate(offer.vatPercent());
            if (!isValid(offer) || vatRate.isEmpty()) {
                rejected.add(String.valueOf(offer.sku()));
            } else if (productRepository.existsBySupplierSku(offer.sku())) {
                skipped.add(offer.sku());
            } else {
                Product product = new Product(offer.name(), offer.description(), offer.price(), offer.stock(),
                        ProductType.PRODUCT, vatRate.get(), 0, category(offer.category()));
                product.setSupplierSku(offer.sku());
                imported.add(productRepository.save(product));
            }
        }
        return new ImportResult(imported, skipped, rejected);
    }

    private static boolean isValid(SupplierProduct p) {
        return hasText(p.sku()) && hasText(p.name()) && hasText(p.category())
                && p.price() != null && p.price().signum() > 0
                && p.stock() != null && p.stock() >= 0;
    }

    private static boolean hasText(String s) {
        return s != null && !s.isBlank();
    }

    private static Optional<VatRate> vatRate(Integer percent) {
        return Arrays.stream(VatRate.values())
                .filter(rate -> percent != null && rate.getPercent() == percent)
                .findFirst();
    }

    /** Постоечка категорија со тоа име, или нова главна категорија. */
    private Category category(String name) {
        return categoryRepository.findFirstByNameIgnoreCase(name.trim())
                .orElseGet(() -> categoryRepository.save(new Category(name.trim(), null)));
    }

    /** Увезени производи, и sku на прескокнатите (веќе увезени) и одбиените (невалидни). */
    public record ImportResult(List<Product> imported, List<String> skipped, List<String> rejected) {
    }
}
