package com.dinomarket.repository;

import com.dinomarket.model.Category;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    List<Category> findByParentIsNullOrderByName();

    Optional<Category> findFirstByNameIgnoreCase(String name);
}
