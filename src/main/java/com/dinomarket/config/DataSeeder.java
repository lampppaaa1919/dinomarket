package com.dinomarket.config;

import com.dinomarket.model.*;
import com.dinomarket.repository.CategoryRepository;
import com.dinomarket.repository.CouponRepository;
import com.dinomarket.repository.ProductRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static com.dinomarket.model.ProductType.PRODUCT;
import static com.dinomarket.model.ProductType.SERVICE;
import static com.dinomarket.model.VatRate.*;

/**
 * Почетни податоци (категории, производи, услуги, купони) при стартување.
 * Не се вчитува во профилот „test“, за тестовите сами да си ги креираат податоците.
 */
@Component
@Profile("!test")
public class DataSeeder implements CommandLineRunner {

    private final CategoryRepository categories;
    private final ProductRepository products;
    private final CouponRepository coupons;

    public DataSeeder(CategoryRepository categories, ProductRepository products, CouponRepository coupons) {
        this.categories = categories;
        this.products = products;
        this.coupons = coupons;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (categories.count() > 0) {
            return;
        }

        Category electronics = category("Електроника", null);
        Category laptops = category("Лаптопи", electronics);
        Category phones = category("Телефони", electronics);
        Category accessories = category("Додатоци", electronics);

        Category food = category("Храна и пијалоци", null);
        Category fruit = category("Овошје и зеленчук", food);
        Category drinks = category("Пијалоци", food);

        Category home = category("Дом и градина", null);
        Category furniture = category("Мебел", home);
        Category tools = category("Алати", home);

        Category services = category("Услуги", null);
        Category repairs = category("Поправки", services);
        Category installations = category("Инсталации", services);

        product("Лаптоп Dino Pro 15", "15.6\" екран, 16 GB RAM, 512 GB SSD", "54990", 5, PRODUCT, STANDARD, 10, laptops);
        product("Лаптоп Dino Air 13", "13.3\" екран, 8 GB RAM, 256 GB SSD", "34990", 2, PRODUCT, STANDARD, 0, laptops);
        product("Лаптоп Dino Gamer X", "RTX графика, 32 GB RAM", "89990", 0, PRODUCT, STANDARD, 0, laptops);
        product("Паметен телефон T-Rex 12", "6.5\" екран, 128 GB", "24990", 8, PRODUCT, STANDARD, 15, phones);
        product("Телефон Raptor Mini", "Мал и лесен телефон", "12490", 3, PRODUCT, STANDARD, 0, phones);
        product("USB-C полнач 65W", "Брзо полнење", "1490", 40, PRODUCT, STANDARD, 0, accessories);
        product("Безжичен глушец", "Тивок клик, 2.4 GHz", "790", 25, PRODUCT, STANDARD, 20, accessories);

        product("Јаболка (1 kg)", "Домашни јаболка од Преспа", "70", 200, PRODUCT, PREFERENTIAL, 0, fruit);
        product("Банани (1 kg)", "Увезени банани", "110", 150, PRODUCT, PREFERENTIAL, 10, fruit);
        product("Домати (1 kg)", "Струмички домати", "90", 0, PRODUCT, PREFERENTIAL, 0, fruit);
        product("Минерална вода 1.5L", "Природна минерална вода", "45", 500, PRODUCT, PREFERENTIAL, 0, drinks);
        product("Сок од портокал 1L", "100% цеден", "150", 60, PRODUCT, PREFERENTIAL, 5, drinks);

        product("Канцелариски стол", "Ергономски, со потпирачи", "7990", 6, PRODUCT, STANDARD, 25, furniture);
        product("Работна маса 120x60", "Бела, дрвена", "5990", 4, PRODUCT, STANDARD, 0, furniture);
        product("Дупчалка 800W", "Со куфер и додатоци", "3490", 10, PRODUCT, STANDARD, 0, tools);
        product("Сет одвртувачи (12 дела)", "Магнетни врвови", "890", 30, PRODUCT, STANDARD, 0, tools);

        product("Поправка на лаптоп", "Дијагностика и поправка (без делови)", "1500", 0, SERVICE, STANDARD, 0, repairs);
        product("Замена на екран на телефон", "Работа, без делот", "1200", 0, SERVICE, STANDARD, 10, repairs);
        product("Инсталација на оперативен систем", "Windows или Linux, со драјвери", "800", 0, SERVICE, STANDARD, 0, installations);
        product("Монтажа на мебел", "Монтажа во вашиот дом", "1200", 0, SERVICE, REDUCED, 0, installations);

        coupons.save(new Coupon("DINO10", 10, new BigDecimal("1000"), true));
        coupons.save(new Coupon("WELCOME5", 5, BigDecimal.ZERO, true));
        coupons.save(new Coupon("BIG20", 20, new BigDecimal("50000"), true));
        coupons.save(new Coupon("SUMMER25", 25, BigDecimal.ZERO, false));
    }

    private Category category(String name, Category parent) {
        return categories.save(new Category(name, parent));
    }

    private void product(String name, String description, String price, int stock,
                         ProductType type, VatRate vat, int discount, Category category) {
        products.save(new Product(name, description, new BigDecimal(price), stock, type, vat, discount, category));
    }
}
