package ddd_block.valueObject;

public record Money(String country, String currency, double amount) {


    public static Money of(String country, double amount) {
        String currency = findCurrency(country);
        return new Money(country, currency, amount);
    }

    private static String findCurrency(String country) {
        return switch(country.toUpperCase()) {
            case "USA" -> "USD";
            case "POLAND" -> "PLN";
            case "ITALY", "GERMANY", "AUSTRIA" -> "EUR";
            default -> throw new IllegalArgumentException();
        };
    }
}
