package ddd_block.domain;

import java.time.LocalDate;

public class ProductPricingWithAggregateState {
    public static void main(String[] args) {

        // ========== SIMPLE AGGREGATE WITH PRICING ==========
        Product product = Product.create(
                ProductId.of("PROD-001"),
                "Laptop",
                Money.of(1000, "PLN"),
                Category.ELECTRONICS
        );

        // Initially, product has no pricing calculated
        System.out.println("Initial state - Pricing: " + product.getPricing());

        // ========== PROVIDERS ==========

        DiscountProvider discountProvider = new DiscountProvider() {
            @Override
            public double getDiscount(Category category) {
                return switch (category) {
                    case ELECTRONICS -> 0.10;
                    case CLOTHING -> 0.20;
                    case FOOD -> 0.05;
                };
            }
        };

        // blue monday discount
        DiscountProvider blueMondayDiscount = new DiscountProvider() {
            @Override
            public double getDiscount(Category category) {
                return switch (category) {
                    case ELECTRONICS -> 0.10;
                    case CLOTHING -> 0.00;
                    case FOOD -> 0.00;
                };
            }
        };



        TaxProvider taxProvider = new TaxProvider() {
            @Override
            public double getTaxRate(Category category) {
                return switch (category) {
                    case ELECTRONICS -> 0.23;
                    case CLOTHING -> 0.23;
                    case FOOD -> 0.08;
                };
            }
        };

        SeasonalBonusProvider seasonalProvider = new SeasonalBonusProvider() {
            @Override
            public double getBonus(LocalDate date) {
                int month = date.getMonthValue();
                if (month == 11) return 0.15;  // Black Friday
                if (month == 12) return 0.10;  // Christmas
                return 0.0;
            }
        };

        // ========== STRATEGY THAT RETURNS PRICING VALUE OBJECT ==========

        PricingCalculator pricingCalculator = new PricingCalculator() {
            @Override
            public Pricing calculate(
                    Product product,
                    DiscountProvider discountProvider,
                    TaxProvider taxProvider
            ) {
                Money basePrice = product.getBasePrice();
                Category category = product.getCategory();

                // Step 1: Calculate discount
                double discountRate = discountProvider.getDiscount(category);
                Money discountAmount = Money.of(
                        basePrice.amount() * discountRate,
                        basePrice.currency()
                );

                // Step 2: Calculate net (after discount)
                Money netAmount = Money.of(
                        basePrice.amount() - discountAmount.amount(),
                        basePrice.currency()
                );

                // Step 3: Calculate tax
                double taxRate = taxProvider.getTaxRate(category);
                Money taxAmount = Money.of(
                        netAmount.amount() * taxRate,
                        basePrice.currency()
                );

                // Step 4: Calculate gross (final price)
                Money grossAmount = Money.of(
                        netAmount.amount() + taxAmount.amount(),
                        basePrice.currency()
                );

                // Return complete pricing breakdown
                return Pricing.of(
                        basePrice,
                        discountAmount,
                        netAmount,
                        taxAmount,
                        grossAmount,
                        false  // Not seasonal
                );
            }
        };

        // ========== STRATEGY WITH SEASONAL PRICING ==========

        SeasonalPricingCalculator seasonalCalculator = new SeasonalPricingCalculator() {
            @Override
            public Pricing calculate(
                    Product product,
                    DiscountProvider discountProvider,
                    TaxProvider taxProvider,
                    SeasonalBonusProvider seasonalProvider,
                    LocalDate purchaseDate
            ) {
                Money basePrice = product.getBasePrice();
                Category category = product.getCategory();

                // Step 1: Regular discount
                double regularDiscount = discountProvider.getDiscount(category);

                // Step 2: Seasonal bonus
                double seasonalBonus = seasonalProvider.getBonus(purchaseDate);

                // Step 3: Total discount
                double totalDiscountRate = regularDiscount + seasonalBonus;
                Money discountAmount = Money.of(
                        basePrice.amount() * totalDiscountRate,
                        basePrice.currency()
                );

                // Step 4: Net after discount
                Money netAmount = Money.of(
                        basePrice.amount() - discountAmount.amount(),
                        basePrice.currency()
                );

                // Step 5: Tax
                double taxRate = taxProvider.getTaxRate(category);
                Money taxAmount = Money.of(
                        netAmount.amount() * taxRate,
                        basePrice.currency()
                );

                // Step 6: Gross
                Money grossAmount = Money.of(
                        netAmount.amount() + taxAmount.amount(),
                        basePrice.currency()
                );

                return Pricing.of(
                        basePrice,
                        discountAmount,
                        netAmount,
                        taxAmount,
                        grossAmount,
                        seasonalBonus > 0  // Mark as seasonal if bonus applied
                );
            }
        };

        // ========== EXECUTE: Calculate and Update Aggregate ==========

        // Scenario 1: Regular pricing
        Pricing regularPricing = pricingCalculator.calculate(
                product,
                discountProvider,
                taxProvider
        );

        product.updatePricing(regularPricing);

        System.out.println("\n=== Regular Pricing ===");
        System.out.println("Product: " + product.getName());
        System.out.println(product.getPricing());

        // Scenario 2: Black Friday pricing
        LocalDate blackFriday = LocalDate.of(2025, 11, 28);
        Pricing blackFridayPricing = seasonalCalculator.calculate(
                product,
                discountProvider,
                taxProvider,
                seasonalProvider,
                blackFriday
        );

        product.updatePricing(blackFridayPricing);

        System.out.println("\n=== Black Friday Pricing ===");
        System.out.println("Product: " + product.getName());
        System.out.println(product.getPricing());

        // Scenario 3: Access pricing components
        System.out.println("\n=== Detailed Breakdown ===");
        Pricing currentPricing = product.getPricing();
        System.out.println("Base Price: " + currentPricing.basePrice().amount() + " PLN");
        System.out.println("Discount: -" + currentPricing.discountAmount().amount() + " PLN");
        System.out.println("Net (after discount): " + currentPricing.netAmount().amount() + " PLN");
        System.out.println("Tax: +" + currentPricing.taxAmount().amount() + " PLN");
        System.out.println("Gross (final): " + currentPricing.grossAmount().amount() + " PLN");
        System.out.println("Seasonal? " + currentPricing.isSeasonal());
    }
}

// ========== AGGREGATE WITH PRICING STATE ==========

class Product {
    private final ProductId id;
    private final String name;
    private final Money basePrice;
    private final Category category;
    private Pricing pricing;  // <-- State holds pricing breakdown

    private Product(ProductId id, String name, Money basePrice, Category category) {
        this.id = id;
        this.name = name;
        this.basePrice = basePrice;
        this.category = category;
        this.pricing = null;  // Initially no pricing calculated
    }

    public static Product create(ProductId id, String name, Money basePrice, Category category) {
        return new Product(id, name, basePrice, category);
    }

    // Domain method: Update pricing (only called after calculation)
    public void updatePricing(Pricing pricing) {
        if (pricing == null) {
            throw new IllegalArgumentException("Pricing cannot be null");
        }

        // Validate pricing is for this product's base price
        if (!pricing.basePrice().equals(this.basePrice)) {
            throw new IllegalStateException("Pricing base price doesn't match product base price");
        }

        this.pricing = pricing;
    }

    // Query method: Check if pricing is available
    public boolean hasPricing() {
        return pricing != null;
    }

    // Query method: Get final price (convenience)
    public Money getFinalPrice() {
        if (pricing == null) {
            throw new IllegalStateException("Pricing not calculated yet");
        }
        return pricing.grossAmount();
    }

    // Getters
    public ProductId getId() { return id; }
    public String getName() { return name; }
    public Money getBasePrice() { return basePrice; }
    public Category getCategory() { return category; }
    public Pricing getPricing() { return pricing; }
}

// ========== PRICING VALUE OBJECT (Full breakdown) ==========

record Pricing(
        Money basePrice,
        Money discountAmount,
        Money netAmount,
        Money taxAmount,
        Money grossAmount,
        boolean isSeasonal
) {
    public static Pricing of(
            Money basePrice,
            Money discountAmount,
            Money netAmount,
            Money taxAmount,
            Money grossAmount,
            boolean isSeasonal
    ) {
        // Validation: ensure calculations are correct
        if (!netAmount.equals(Money.of(
                basePrice.amount() - discountAmount.amount(),
                basePrice.currency()
        ))) {
            throw new IllegalArgumentException("Net amount calculation is incorrect");
        }

        if (!grossAmount.equals(Money.of(
                netAmount.amount() + taxAmount.amount(),
                basePrice.currency()
        ))) {
            throw new IllegalArgumentException("Gross amount calculation is incorrect");
        }

        return new Pricing(
                basePrice,
                discountAmount,
                netAmount,
                taxAmount,
                grossAmount,
                isSeasonal
        );
    }

    @Override
    public String toString() {
        return String.format(
                "Pricing[base=%.2f, discount=-%.2f, net=%.2f, tax=+%.2f, gross=%.2f, seasonal=%s]",
                basePrice.amount(),
                discountAmount.amount(),
                netAmount.amount(),
                taxAmount.amount(),
                grossAmount.amount(),
                isSeasonal
        );
    }
}

// ========== VALUE OBJECTS ==========

record ProductId(String value) {
    public static ProductId of(String value) {
        return new ProductId(value);
    }
}

record Money(double amount, String currency) {
    public static Money of(double amount, String currency) {
        if (amount < 0) {
            throw new IllegalArgumentException("Amount cannot be negative");
        }
        return new Money(amount, currency);
    }
}

enum Category {
    ELECTRONICS,
    CLOTHING,
    FOOD
}

// ========== PROVIDER INTERFACES ==========

interface DiscountProvider {
    double getDiscount(Category category);
}

interface TaxProvider {
    double getTaxRate(Category category);
}

interface SeasonalBonusProvider {
    double getBonus(LocalDate date);
}

// ========== STRATEGY INTERFACES (Return Value Objects, Don't Modify Aggregate) ==========

interface PricingCalculator {
    Pricing calculate(
            Product product,
            DiscountProvider discountProvider,
            TaxProvider taxProvider
    );
}

interface SeasonalPricingCalculator {
    Pricing calculate(
            Product product,
            DiscountProvider discountProvider,
            TaxProvider taxProvider,
            SeasonalBonusProvider seasonalProvider,
            LocalDate purchaseDate
    );
}

//        ## Output:
//        ```
//Initial state - Pricing: null
//
//        === Regular Pricing ===
//Product: Laptop
//Pricing[base=1000.00, discount=-100.00, net=900.00, tax=+207.00, gross=1107.00, seasonal=false]
//
//        === Black Friday Pricing ===
//Product: Laptop
//Pricing[base=1000.00, discount=-250.00, net=750.00, tax=+172.50, gross=922.50, seasonal=true]
//
//        === Detailed Breakdown ===
//Base Price: 1000.0 PLN
//Discount: -250.0 PLN
//Net (after discount): 750.0 PLN
//Tax: +172.5 PLN
//Gross (final): 922.5 PLN
//Seasonal? true