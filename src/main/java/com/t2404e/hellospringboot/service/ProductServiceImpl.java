package com.t2404e.hellospringboot.service;
import com.t2404e.hellospringboot.dto.*;
import com.t2404e.hellospringboot.entity.Product;
import com.t2404e.hellospringboot.mapper.ProductMapper;
import com.t2404e.hellospringboot.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class ProductServiceImpl implements ProductService {
    private final ProductRepository repository;

    @Override
    public ProductResponse create(ProductRequest request) {
        Product entity = ProductMapper.toEntity(request);
        return ProductMapper.toResponse(repository.save(entity));
    }

    @Override
    public ProductResponse update(Long id, ProductRequest request) {
        Product product = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Product not found"));
        ProductMapper.updateEntity(product, request);
        return ProductMapper.toResponse(repository.save(product));
    }

    @Override
    @Transactional(readOnly = true)
    public ProductResponse getById(Long id) {
        Product p = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Product not found"));
        return ProductMapper.toResponse(p);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductResponse> getAll() {
        return repository.findAll()
                .stream()
                .map(ProductMapper::toResponse)
                .toList();
    }

    @Override
    public void delete(Long id) {
        if (!repository.existsById(id))
            throw new RuntimeException("Product not found");
        repository.deleteById(id);
    }
}
