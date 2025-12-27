package ddd_block.valueConverter;

// ============================================
// DOMAIN LAYER - Business Logic Strategies
// ============================================

// Strategy interfaces live in domain layer
public interface PricingStrategy {
    Money calculatePrice(Order order);
}

public interface TaxCalculationStrategy {
    Money calculateTax(Order order, Money subtotal);
}

// Domain implementations
public class StandardPricingStrategy implements PricingStrategy {
    @Override
    public Money calculatePrice(Order order) {
        return order.getItems().stream()
                .map(item -> item.getUnitPrice().multiply(item.getQuantity()))
                .reduce(Money.ZERO, Money::add);
    }
}

public class VIPPricingStrategy implements PricingStrategy {
    private static final BigDecimal DISCOUNT = new BigDecimal("0.15");

    @Override
    public Money calculatePrice(Order order) {
        Money standardPrice = order.getItems().stream()
                .map(item -> item.getUnitPrice().multiply(item.getQuantity()))
                .reduce(Money.ZERO, Money::add);

        return standardPrice.subtract(standardPrice.multiply(DISCOUNT));
    }
}

// ============================================
// APPLICATION LAYER - Strategy Selection
// ============================================

@Service
public class OrderPricingService {

    public OrderTotal calculateTotal(Order order, Customer customer) {
        // Application layer chooses strategy based on policy
        PricingStrategy pricingStrategy = selectPricingStrategy(customer);
        TaxCalculationStrategy taxStrategy = selectTaxStrategy(order);

        Money subtotal = pricingStrategy.calculatePrice(order);
        Money tax = taxStrategy.calculateTax(order, subtotal);

        return new OrderTotal(subtotal, tax);
    }

    private PricingStrategy selectPricingStrategy(Customer customer) {
        // Policy decision in application layer
        if (customer.isVIP()) {
            return new VIPPricingStrategy();
        }
        return new StandardPricingStrategy();
    }

    private TaxCalculationStrategy selectTaxStrategy(Order order) {
        return new RegionalTaxStrategy(order.getShippingAddress().getRegion());
    }
}

// ============================================
// DOMAIN LAYER - Value Objects
// ============================================

public class Money {
    private final BigDecimal amount;
    private final Currency currency;

    public Money(BigDecimal amount, Currency currency) {
        if (amount.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Money cannot be negative");
        }
        this.amount = amount;
        this.currency = currency;
    }

    public Money add(Money other) {
        validateSameCurrency(other);
        return new Money(this.amount.add(other.amount), this.currency);
    }

    public Money multiply(BigDecimal factor) {
        return new Money(this.amount.multiply(factor), this.currency);
    }

    // ... other methods
}

// ============================================
// INFRASTRUCTURE LAYER - JPA Converters
// ============================================

@Converter(autoApply = true)
public class MoneyConverter implements AttributeConverter<Money, String> {

    @Override
    public String convertToDatabaseColumn(Money money) {
        if (money == null) {
            return null;
        }
        // Convert to database representation: "100.50|USD"
        return money.getAmount().toPlainString() + "|" + money.getCurrency().getCurrencyCode();
    }

    @Override
    public Money convertToEntityAttribute(String dbData) {
        if (dbData == null || dbData.isEmpty()) {
            return null;
        }
        // Convert from database representation
        String[] parts = dbData.split("\\|");
        BigDecimal amount = new BigDecimal(parts[0]);
        Currency currency = Currency.getInstance(parts[1]);
        return new Money(amount, currency);
    }
}

@Converter(autoApply = true)
public class PublisherConverter implements AttributeConverter<Publisher, String> {

    @Override
    public String convertToDatabaseColumn(Publisher publisher) {
        if (publisher == null) {
            return null;
        }
        // Store value object as JSON or delimited string
        return publisher.getName(); // Simplified
    }

    @Override
    public Publisher convertToEntityAttribute(String dbData) {
        if (dbData == null) {
            return null;
        }
        return new Publisher(dbData);
    }
}

// ============================================
// DOMAIN ENTITY - Using Both Patterns
// ============================================

@Entity
@Table(name = "books")
public class Book {

    @Id
    private Long id;

    private String title;

    // Converter handles Money <-> Database mapping
    @Convert(converter = MoneyConverter.class)
    @Column(name = "price")
    private Money price;

    @Convert(converter = PublisherConverter.class)
    @Column(name = "publisher_data")
    private Publisher publisher;

    // Domain behavior
    public Money calculateDiscountedPrice(DiscountStrategy discountStrategy) {
        // Strategy determines business logic
        return discountStrategy.applyDiscount(this.price, this);
    }

    public void updatePrice(Money newPrice, PricingPolicy policy) {
        // Policy validates business rules
        if (!policy.isValidPriceChange(this.price, newPrice)) {
            throw new InvalidPriceChangeException();
        }
        this.price = newPrice;
    }
}

// ============================================
// COMPLETE EXAMPLE WITH BOTH PATTERNS
// ============================================

// Domain Strategy
public interface DiscountStrategy {
    Money applyDiscount(Money originalPrice, Book book);
}

public class SeasonalDiscountStrategy implements DiscountStrategy {
    private final BigDecimal discountPercentage;

    public SeasonalDiscountStrategy(BigDecimal discountPercentage) {
        this.discountPercentage = discountPercentage;
    }

    @Override
    public Money applyDiscount(Money originalPrice, Book book) {
        BigDecimal discount = originalPrice.getAmount()
                .multiply(discountPercentage)
                .divide(new BigDecimal("100"), RoundingMode.HALF_UP);

        return new Money(
                originalPrice.getAmount().subtract(discount),
                originalPrice.getCurrency()
        );
    }
}

// Application Service combining both
@Service
@Transactional
public class BookPricingService {

    @Autowired
    private BookRepository bookRepository;

    public BookPriceResponse calculateBookPrice(Long bookId, String customerType) {
        // 1. Load entity (converters restore value objects from DB)
        Book book = bookRepository.findById(bookId)
                .orElseThrow(() -> new BookNotFoundException(bookId));

        // 2. Select strategy based on application policy
        DiscountStrategy strategy = selectDiscountStrategy(customerType);

        // 3. Domain logic executes with strategy
        Money finalPrice = book.calculateDiscountedPrice(strategy);

        // 4. When entity is saved, converters persist value objects
        return new BookPriceResponse(
                book.getTitle(),
                book.getPrice(), // Original price
                finalPrice        // Discounted price
        );
    }

    private DiscountStrategy selectDiscountStrategy(String customerType) {
        return switch (customerType) {
            case "VIP" -> new SeasonalDiscountStrategy(new BigDecimal("20"));
            case "STUDENT" -> new SeasonalDiscountStrategy(new BigDecimal("15"));
            default -> new NoDiscountStrategy();
        };
    }
}
