import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.InputMismatchException;
import java.util.List;
import java.util.Optional;
import java.util.Scanner;
import java.util.function.Predicate;
import java.util.stream.Collectors;

class InvalidProductException extends Exception {
    public InvalidProductException(String message) {
        super(message);
    }
}

class ProductNotFoundException extends Exception {
    public ProductNotFoundException(String message) {
        super(message);
    }
}

class InsufficientQuantityException extends Exception {
    public InsufficientQuantityException(String message) {
        super(message);
    }
}

abstract class Product {
    private final int productId;
    private final String productName;
    private final double price;
    private int quantity;

    public Product(int productId, String productName, double price, int quantity)
            throws InvalidProductException {
        if (productName == null || productName.trim().isEmpty()) {
            throw new InvalidProductException("Product name cannot be empty.");
        }
        if (price < 0) {
            throw new InvalidProductException("Product price cannot be negative.");
        }
        if (quantity <= 0) {
            throw new InvalidProductException("Product quantity must be greater than zero.");
        }
        this.productId = productId;
        this.productName = productName;
        this.price = price;
        this.quantity = quantity;
    }
    public int getProductId()      { return productId; }
    public String getProductName() { return productName; }
    public double getPrice()       { return price; }
    public int getQuantity()       { return quantity; }

    public void reduceStock(int units)   { quantity -= units; }
    
    public void increaseStock(int units) { quantity += units; }

    public abstract String getCategory();

    public abstract Product copyWithQuantity(int newQuantity) throws InvalidProductException;

    public double calculatePrice() {
        return price * quantity;
    }

    public void displayProductDetails() {
        System.out.printf("ID: %-3d | %-12s | %-11s | Price: SAR %-7s | Stock: %d",
                productId, productName, getCategory(), formatMoney(price), quantity);
    }

    public static String formatMoney(double value) {
        if (value == Math.rint(value)) {
            return String.valueOf((long) value);
        }
        return String.format("%.2f", value);
    }
}

class ElectronicProduct extends Product {
    
    private static final double EXTRA_WARRANTY_RATE = 0.05;

    private final int warrantyPeriod;
    private final String brand;

    public ElectronicProduct(int id, String name, double price, int quantity,
                             int warrantyPeriod, String brand) throws InvalidProductException {
        super(id, name, price, quantity);
        if (warrantyPeriod < 0) {
            throw new InvalidProductException("Warranty period cannot be negative.");
        }
        this.warrantyPeriod = warrantyPeriod;
        this.brand = brand;
    }

    public int getWarrantyPeriod() { return warrantyPeriod; }
    public String getBrand()       { return brand; }

    @Override
    public String getCategory() { return "Electronics"; }

    @Override
    public Product copyWithQuantity(int q) throws InvalidProductException {
        return new ElectronicProduct(getProductId(), getProductName(), getPrice(), q, warrantyPeriod, brand);
    }

    @Override
    public double calculatePrice() {
        double extraYears = Math.max(0, warrantyPeriod - 1);
        return getPrice() * getQuantity() * (1 + extraYears * EXTRA_WARRANTY_RATE);
    }

    @Override
    public void displayProductDetails() {
        super.displayProductDetails();
        System.out.print(" | Brand: " + brand + " | Warranty: " + warrantyPeriod + " yr");
        System.out.println();
    }
}

class ClothingProduct extends Product {
    
    private static final double LARGE_SIZE_SURCHARGE = 0.05;

    private final String size;
    private final String material;

    public ClothingProduct(int id, String name, double price, int quantity,
                           String size, String material) throws InvalidProductException {
        super(id, name, price, quantity);
        this.size = size;
        this.material = material;
    }

    public String getSize()     { return size; }
    public String getMaterial() { return material; }

    @Override
    public String getCategory() { return "Clothing"; }

    @Override
    public Product copyWithQuantity(int q) throws InvalidProductException {
        return new ClothingProduct(getProductId(), getProductName(), getPrice(), q, size, material);
    }

    @Override
    public double calculatePrice() {
        boolean large = size != null && (size.equalsIgnoreCase("XL") || size.equalsIgnoreCase("XXL"));
        return getPrice() * getQuantity() * (large ? 1 + LARGE_SIZE_SURCHARGE : 1);
    }

    @Override
    public void displayProductDetails() {
        super.displayProductDetails();
        System.out.println(" | Size: " + size + " | Material: " + material);
    }
}

class FoodProduct extends Product {
    
    private static final double NEAR_EXPIRY_DISCOUNT = 0.20;
    private static final int NEAR_EXPIRY_DAYS = 3;

    private final LocalDate expiryDate;
    private final LocalDate manufacturingDate;

    public FoodProduct(int id, String name, double price, int quantity,
                       LocalDate manufacturingDate, LocalDate expiryDate) throws InvalidProductException {
        super(id, name, price, quantity);
        if (manufacturingDate == null || expiryDate == null || expiryDate.isBefore(manufacturingDate)) {
            throw new InvalidProductException("Expiry date must not be before the manufacturing date.");
        }
        this.manufacturingDate = manufacturingDate;
        this.expiryDate = expiryDate;
    }

    public LocalDate getExpiryDate()        { return expiryDate; }
    public LocalDate getManufacturingDate() { return manufacturingDate; }

    public boolean isExpired() {
        return expiryDate.isBefore(LocalDate.now());
    }

    @Override
    public String getCategory() { return "Food"; }

    @Override
    public Product copyWithQuantity(int q) throws InvalidProductException {
        return new FoodProduct(getProductId(), getProductName(), getPrice(), q, manufacturingDate, expiryDate);
    }

    @Override
    public double calculatePrice() {
        long daysLeft = ChronoUnit.DAYS.between(LocalDate.now(), expiryDate);
        double factor = (daysLeft <= NEAR_EXPIRY_DAYS) ? 1 - NEAR_EXPIRY_DISCOUNT : 1;
        return getPrice() * getQuantity() * factor;
    }

    @Override
    public void displayProductDetails() {
        super.displayProductDetails();
        System.out.println(" | Mfg: " + manufacturingDate + " | Exp: " + expiryDate
                + (isExpired() ? "  (EXPIRED)" : ""));
    }
}

class ShoppingCart {
    public static final double DISCOUNT_RATE = 0.10;
    public static final double EXPENSIVE_LIMIT = 500;

    private final ArrayList<Product> items = new ArrayList<>();

    public void addProduct(Product catalogProduct, int quantity)
            throws InvalidProductException, InsufficientQuantityException {
        if (catalogProduct instanceof FoodProduct && ((FoodProduct) catalogProduct).isExpired()) {
            throw new InvalidProductException("Expired food product cannot be added to the cart: "
                    + catalogProduct.getProductName());
        }
        if (quantity <= 0) {
            throw new InvalidProductException("Product quantity must be greater than zero.");
        }
        if (quantity > catalogProduct.getQuantity()) {
            throw new InsufficientQuantityException("Only " + catalogProduct.getQuantity()
                    + " unit(s) of " + catalogProduct.getProductName() + " are available.");
        }

        Optional<Product> existing = findInCart(catalogProduct.getProductId());
        if (existing.isPresent()) {
            Product old = existing.get();
            items.set(items.indexOf(old), catalogProduct.copyWithQuantity(old.getQuantity() + quantity));
        } else {
            items.add(catalogProduct.copyWithQuantity(quantity));
        }
        catalogProduct.reduceStock(quantity);
    }

    public void removeProduct(int productId, List<Product> catalog) throws ProductNotFoundException {
        Product line = findInCart(productId).orElseThrow(() ->
                new ProductNotFoundException("Product with ID " + productId + " does not exist in the cart."));
        items.remove(line);
        catalog.stream()
               .filter(p -> p.getProductId() == productId)
               .findFirst()
               .ifPresent(p -> p.increaseStock(line.getQuantity()));
    }

    public Optional<Product> findInCart(int productId) {
        return items.stream().filter(p -> p.getProductId() == productId).findFirst();
    }

    public boolean isEmpty()          { return items.isEmpty(); }
    public List<Product> getItems()   { return items; }
    public void clear()               { items.clear(); }

    public void displayCartItems() {
        System.out.println("Shopping Cart:\n");
        if (items.isEmpty()) {
            System.out.println("(The cart is empty)");
            return;
        }
        items.forEach(p -> System.out.printf("%-12s SAR %-7s%s%n", p.getProductName(),
                Product.formatMoney(p.calculatePrice()),
                p.getQuantity() > 1 ? "  (x" + p.getQuantity() + ")" : ""));
    }

    public double calculateTotal() {
        return items.stream().mapToDouble(Product::calculatePrice).sum();
    }

    public double applyDiscount(Predicate<Product> eligible, double rate) {
        return items.stream().filter(eligible).mapToDouble(p -> p.calculatePrice() * rate).sum();
    }

    public double applyDiscount() {
        return applyDiscount(p -> true, DISCOUNT_RATE);
    }

    public void printAmounts() {
        double total = calculateTotal();
        double discount = applyDiscount();
        System.out.println("\nTotal Amount: SAR " + Product.formatMoney(total));
        System.out.println("\nDiscount (" + (int) (DISCOUNT_RATE * 100) + "%): SAR " + Product.formatMoney(discount));
        System.out.println("\nFinal Amount: SAR " + Product.formatMoney(total - discount));
    }

    public void generateFinalBill() {
        System.out.println("========== FINAL BILL ==========");
        displayCartItems();
        printAmounts();
        System.out.println("================================");
    }

    public static List<Product> sortByPrice(List<Product> products) {
        return products.stream()
                .sorted(Comparator.comparingDouble(Product::getPrice))
                .collect(Collectors.toList());
    }

    public static List<Product> filterExpensive(List<Product> products) {
        return products.stream()
                .filter(p -> p.getPrice() > EXPENSIVE_LIMIT)
                .collect(Collectors.toList());
    }

    public static List<Product> filterElectronics(List<Product> products) {
        return products.stream()
                .filter(p -> p.getCategory().equals("Electronics"))
                .collect(Collectors.toList());
    }
}

public class Faisal {
    private static final List<Product> catalog = new ArrayList<>();
    private static final ShoppingCart cart = new ShoppingCart();
    private static final Scanner in = new Scanner(System.in);

    public static void main(String[] args) {
        loadCatalog();
        boolean running = true;
        while (running) {
            printMenu();
            System.out.print("Enter your choice: ");
            int choice;
            try {
                choice = in.nextInt();
            } catch (InputMismatchException e) {
                in.nextLine();
                System.out.println("\nInvalid input. Please enter a number from the menu.\n");
                continue;
            } catch (java.util.NoSuchElementException e) {
                break;
            }
            System.out.println();
            switch (choice) {
                case 1: displayProducts(catalog);                       break;
                case 2: addToCart();                                    break;
                case 3: removeFromCart();                               break;
                case 4: cart.displayCartItems();
                        if (!cart.isEmpty()) cart.printAmounts();       break;
                case 5: generateBill();                                 break;
                case 6: displayProducts(ShoppingCart.sortByPrice(catalog)); break;
                case 7: running = false;
                        System.out.println("Thank you for shopping with us. Goodbye!"); break;
                case 8: System.out.println("Products costing more than SAR 500:\n");
                        displayProducts(ShoppingCart.filterExpensive(catalog)); break;
                case 9: System.out.println("Electronics products:\n");
                        displayProducts(ShoppingCart.filterElectronics(catalog)); break;
                default: System.out.println("Invalid choice. Please select 1-9.");
            }
            System.out.println();
        }
    }

    private static void printMenu() {
        System.out.println("1. Display Products");
        System.out.println("2. Add Product to Cart");
        System.out.println("3. Remove Product");
        System.out.println("4. Display Shopping Cart");
        System.out.println("5. Generate Bill");
        System.out.println("6. Sort Products by Price");
        System.out.println("7. Exit");
        System.out.println("8. Show Products above SAR 500");
        System.out.println("9. Show Electronics Products");
        System.out.println();
    }

    private static void loadCatalog() {
        try {
            LocalDate today = LocalDate.now();
            catalog.add(new ElectronicProduct(1, "Laptop", 3000, 5, 1, "Dell"));
            catalog.add(new ElectronicProduct(2, "Mobile", 1500, 10, 1, "Samsung"));
            catalog.add(new ElectronicProduct(3, "Headphones", 300, 20, 1, "Sony"));
            catalog.add(new ElectronicProduct(4, "Smart TV", 2200, 3, 3, "LG"));
            catalog.add(new ClothingProduct(5, "T-Shirt", 80, 30, "M", "Cotton"));
            catalog.add(new ClothingProduct(6, "Jacket", 650, 8, "XL", "Leather"));
            catalog.add(new FoodProduct(7, "Milk", 12.5, 50, today.minusDays(2), today.plusDays(10)));
            catalog.add(new FoodProduct(8, "Yogurt", 6, 25, today.minusDays(30), today.minusDays(5)));
        } catch (InvalidProductException e) {
            System.out.println("Error while loading catalog: " + e.getMessage());
        }
    }

    private static void displayProducts(List<Product> list) {
        if (list.isEmpty()) {
            System.out.println("No products found.");
            return;
        }
        list.forEach(Product::displayProductDetails);
    }

    private static void addToCart() {
        try {
            System.out.print("Enter product ID: ");
            int id = in.nextInt();
            System.out.print("Enter quantity: ");
            int qty = in.nextInt();
            Product p = catalog.stream().filter(x -> x.getProductId() == id).findFirst()
                    .orElseThrow(() -> new ProductNotFoundException("Product with ID " + id + " was not found."));
            cart.addProduct(p, qty);
            System.out.println("\nAdded " + qty + " x " + p.getProductName() + " to the cart.");
        } catch (InputMismatchException e) {
            in.nextLine();
            System.out.println("\nInvalid input. Please enter numbers only.");
        } catch (InvalidProductException | ProductNotFoundException | InsufficientQuantityException e) {
            System.out.println("\nError: " + e.getMessage());
        }
    }

    private static void removeFromCart() {
        try {
            System.out.print("Enter product ID to remove: ");
            int id = in.nextInt();
            cart.removeProduct(id, catalog);
            System.out.println("\nProduct removed from the cart.");
        } catch (InputMismatchException e) {
            in.nextLine();
            System.out.println("\nInvalid input. Please enter a number.");
        } catch (ProductNotFoundException e) {
            System.out.println("\nError: " + e.getMessage());
        }
    }

    private static void generateBill() {
        if (cart.isEmpty()) {
            System.out.println("The cart is empty. Nothing to bill.");
            return;
        }
        cart.generateFinalBill();
        cart.clear();
        System.out.println("Thank you for your purchase!");
    }
}
