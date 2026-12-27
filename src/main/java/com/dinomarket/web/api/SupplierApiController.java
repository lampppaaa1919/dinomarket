package com.dinomarket.web.api;

import com.dinomarket.service.PriceCalculator;
import com.dinomarket.service.SupplierService;
import com.dinomarket.supplier.SupplierProduct;
import com.dinomarket.web.api.dto.ApiDtos.ImportResultDto;
import com.dinomarket.web.api.dto.ApiDtos.ProductDto;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST API за производите од добавувачот.
 * <pre>
 * GET  /api/supplier/products   - понудата од надворешното API (не се зачувува)
 * POST /api/supplier/import     - ја увезува понудата во каталогот
 * </pre>
 * Ако добавувачот не е достапен → 502 Bad Gateway.
 */
@RestController
@RequestMapping("/api/supplier")
public class SupplierApiController {

    private final SupplierService supplierService;
    private final PriceCalculator priceCalculator;

    public SupplierApiController(SupplierService supplierService, PriceCalculator priceCalculator) {
        this.supplierService = supplierService;
        this.priceCalculator = priceCalculator;
    }

    @GetMapping("/products")
    public List<SupplierProduct> offer() {
        return supplierService.getOffer();
    }

    @PostMapping("/import")
    public ImportResultDto importProducts() {
        SupplierService.ImportResult result = supplierService.importProducts();
        List<ProductDto> imported = result.imported().stream()
                .map(p -> ProductDto.from(p, priceCalculator.discountedUnitPrice(p)))
                .toList();
        return new ImportResultDto(imported, result.skipped(), result.rejected());
    }
}
