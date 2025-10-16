package com.t2404e.hellospringboot.repository;

import com.t2404e.hellospringboot.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRepository extends JpaRepository<Product, Long> {

}
