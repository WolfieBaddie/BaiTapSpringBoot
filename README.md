# ProductApp – Spring Boot

Tài liệu này tổng hợp cấu trúc code hiện tại cho dịch vụ **Product** viết bằng **Spring Boot**:

- `ProductAppApplication.java`
- `ProductController.java`
- `ProductService.java`
- `ProductServiceImpl.java`
- `ProductRepository.java`
- `ProductMapper.java`
- `Product.java`
- `ProductRequest.java`
- `ProductResponse.java`

## 1) Kiến trúc tổng thể

Phân lớp rõ ràng theo chuẩn Spring Boot:

- **Controller** (`ProductController`) — Lớp HTTP/REST (endpoint, map request/response)
- **Service** (`ProductService`, `ProductServiceImpl`) — Nghiệp vụ, biên giao dịch (transaction boundary)
- **Repository** (`ProductRepository`) — Truy cập dữ liệu qua Spring Data JPA
- **Mapper** (`ProductMapper`) — Chuyển đổi Entity ↔ DTO
- **Domain** (`Product`) — JPA entity
- **DTOs** (`ProductRequest`, `ProductResponse`) — Model vào/ra API
- **Bootstrap** (`ProductAppApplication`) — Lớp chạy chính `@SpringBootApplication`

Đây là stack CRUD chuẩn, phù hợp cho dịch vụ sản phẩm.

## 2) Domain Model (Entity)

**File:** `Product.java` (upload bị rút gọn)

**Trường khuyến nghị:**

```java
@Entity
@Table(name = "products")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Product {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(length = 1000)
    private String description;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal price;

    @Column(nullable = false)
    private Integer quantity; // tồn kho

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    @PrePersist
    void prePersist() {
        var now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void preUpdate() {
        this.updatedAt = Instant.now();
    }
}
```

## 3) DTOs

**Files:** `ProductRequest.java`, `ProductResponse.java` (bị rút gọn)

### `ProductRequest` (input)

```java
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class ProductRequest {
    @NotBlank
    @Size(max = 200)
    private String name;

    @Size(max = 1000)
    private String description;

    @NotNull
    @DecimalMin(value = "0.00")
    @Digits(integer = 17, fraction = 2)
    private BigDecimal price;

    @NotNull
    @Min(0)
    private Integer quantity;
}
```

### `ProductResponse` (output)

```java
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class ProductResponse {
    private Long id;
    private String name;
    private String description;
    private BigDecimal price;
    private Integer quantity;
    private Instant createdAt;
    private Instant updatedAt;
}
```

## 4) Mapper

**File:** `ProductMapper.java` (bị rút gọn)

**Khuyến nghị:** dùng MapStruct hoặc mapper thủ công.

```java
@Mapper(componentModel = "spring")
public interface ProductMapper {
    Product toEntity(ProductRequest request);
    @Mapping(target = "id", source = "id")
    ProductResponse toResponse(Product product);
    void update(@MappingTarget Product target, ProductRequest request);
}
```

## 5) Repository

**File:** `ProductRepository.java`

```java
public interface ProductRepository extends JpaRepository<Product, Long> {
    Optional<Product> findByNameIgnoreCase(String name);
    @Query("select p from Product p where (:name is null or lower(p.name) like lower(concat('%', :name, '%')))")
    Page<Product> search(@Param("name") String name, Pageable pageable);
}
```

## 6) Service Layer

**Files:** `ProductService.java`, `ProductServiceImpl.java`

### Interface

```java
public interface ProductService {
    ProductResponse create(ProductRequest request);
    ProductResponse getById(Long id);
    Page<ProductResponse> list(String name, Pageable pageable);
    ProductResponse update(Long id, ProductRequest request);
    void delete(Long id);
}
```

### Implementation

```java
@Service
@RequiredArgsConstructor
@Transactional
public class ProductServiceImpl implements ProductService {

    private final ProductRepository repository;
    private final ProductMapper mapper;

    @Override
    public ProductResponse create(ProductRequest request) {
        var entity = mapper.toEntity(request);
        var saved = repository.save(entity);
        return mapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public ProductResponse getById(Long id) {
        var entity = repository.findById(id)
            .orElseThrow(() -> new NotFoundException("Product not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional(readOnly = true)
    public Page<ProductResponse> list(String name, Pageable pageable) {
        var page = repository.search(name, pageable);
        return page.map(mapper::toResponse);
    }

    public ProductResponse update(Long id, ProductRequest request) {
        var entity = repository.findById(id)
            .orElseThrow(() -> new NotFoundException("Product not found: " + id));
        mapper.update(entity, request);
        var saved = repository.save(entity);
        return mapper.toResponse(saved);
    }

    public void delete(Long id) {
        if (!repository.existsById(id)) {
            throw new NotFoundException("Product not found: " + id);
        }
        repository.deleteById(id);
    }
}
```

## 7) Controller

**File:** `ProductController.java`

```java
@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService service;

    @GetMapping
    public ResponseEntity<Page<ProductResponse>> list(
            @RequestParam(required = false) String name,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var pageable = PageRequest.of(page, size, Sort.by("id").descending());
        return ResponseEntity.ok(service.list(name, pageable));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProductResponse> get(@PathVariable Long id) {
        return ResponseEntity.ok(service.getById(id));
    }

    @PostMapping
    public ResponseEntity<ProductResponse> create(@Valid @RequestBody ProductRequest req) {
        var created = service.create(req);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    public ResponseEntity<ProductResponse> update(@PathVariable Long id,
                                                  @Valid @RequestBody ProductRequest req) {
        return ResponseEntity.ok(service.update(id, req));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
```

## 8) Xử lý lỗi toàn cục

```java
@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError handleValidation(MethodArgumentNotValidException ex) {
        var fieldErrors = ex.getBindingResult().getFieldErrors().stream()
                .map(f -> Map.of("field", f.getField(), "message", f.getDefaultMessage()))
                .toList();
        return new ApiError("VALIDATION_ERROR", "Request validation failed", fieldErrors);
    }

    @ExceptionHandler(NotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ApiError handleNotFound(NotFoundException ex) {
        return new ApiError("NOT_FOUND", ex.getMessage(), null);
    }

    @ExceptionHandler(ConflictException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ApiError handleConflict(ConflictException ex) {
        return new ApiError("CONFLICT", ex.getMessage(), null);
    }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public ApiError handleOther(Exception ex) {
        return new ApiError("INTERNAL_SERVER_ERROR", "Unexpected error", null);
    }
}
```

## 9) Ví dụ API (cURL)

```bash
# Tạo mới
curl -X POST http://localhost:8080/api/products \
  -H "Content-Type: application/json" \
  -d '{
    "name": "iPhone 16",
    "description": "Pro Max 256GB",
    "price": 32990000.00,
    "quantity": 10
  }'

# Danh sách
curl "http://localhost:8080/api/products?page=0&size=20"

# Lấy theo id
curl http://localhost:8080/api/products/1

# Cập nhật
curl -X PUT http://localhost:8080/api/products/1 \
  -H "Content-Type: application/json" \
  -d '{
    "name": "iPhone 16 Pro Max",
    "description": "Titanium, 256GB",
    "price": 33990000.00,
    "quantity": 8
  }'

# Xóa
curl -X DELETE http://localhost:8080/api/products/1
```

## 10) Cấu trúc thư mục

```
src/
  main/
    java/com/t2404e/hellospringboot/
      ProductAppApplication.java
      controller/ProductController.java
      service/ProductService.java
      service/ProductServiceImpl.java
      repository/ProductRepository.java
      mapper/ProductMapper.java
      entity/Product.java
      dto/ProductRequest.java
      dto/ProductResponse.java
      exception/NotFoundException.java
      exception/ConflictException.java
      exception/ApiExceptionHandler.java
    resources/
      application.yml
      schema.sql
      data.sql
  test/
    java/... (unit/slice/integration tests)
```
