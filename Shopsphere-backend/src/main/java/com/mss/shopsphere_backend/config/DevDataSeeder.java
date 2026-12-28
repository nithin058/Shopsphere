package com.mss.shopsphere_backend.config;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.mss.shopsphere_backend.cart.entity.Cart;
import com.mss.shopsphere_backend.cart.entity.CartItem;
import com.mss.shopsphere_backend.cart.repository.CartRepository;
import com.mss.shopsphere_backend.category.entity.Category;
import com.mss.shopsphere_backend.category.repository.CategoryRepository;
import com.mss.shopsphere_backend.inventory.entity.Inventory;
import com.mss.shopsphere_backend.inventory.repository.InventoryRepository;
import com.mss.shopsphere_backend.order.entity.Order;
import com.mss.shopsphere_backend.order.entity.OrderItem;
import com.mss.shopsphere_backend.order.entity.OrderStatus;
import com.mss.shopsphere_backend.order.entity.PaymentStatus;
import com.mss.shopsphere_backend.order.entity.VendorOrder;
import com.mss.shopsphere_backend.order.entity.VendorOrderStatus;
import com.mss.shopsphere_backend.order.repository.OrderRepository;
import com.mss.shopsphere_backend.product.entity.Product;
import com.mss.shopsphere_backend.product.entity.ProductStatus;
import com.mss.shopsphere_backend.product.repository.ProductRepository;
import com.mss.shopsphere_backend.user.entity.User;
import com.mss.shopsphere_backend.user.entity.UserRole;
import com.mss.shopsphere_backend.user.repository.UserRepository;
import com.mss.shopsphere_backend.vendor.entity.Vendor;
import com.mss.shopsphere_backend.vendor.entity.VendorStatus;
import com.mss.shopsphere_backend.vendor.repository.VendorRepository;

/**
 * Opt-in, idempotent development data seeder.
 *
 * Enabled only when {@code shopsphere.seed.enabled=true}
 * (for example via the {@code dev} Spring profile).
 * Never drops, truncates, or overwrites existing records.
 */
@Component
@ConditionalOnProperty(
    name = "shopsphere.seed.enabled",
    havingValue = "true",
    matchIfMissing = false
)
public class DevDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DevDataSeeder.class);

    private final CategoryRepository categoryRepository;
    private final VendorRepository vendorRepository;
    private final ProductRepository productRepository;
    private final InventoryRepository inventoryRepository;
    private final UserRepository userRepository;
    private final CartRepository cartRepository;
    private final OrderRepository orderRepository;

    public DevDataSeeder(
            CategoryRepository categoryRepository,
            VendorRepository vendorRepository,
            ProductRepository productRepository,
            InventoryRepository inventoryRepository,
            UserRepository userRepository,
            CartRepository cartRepository,
            OrderRepository orderRepository) {

        this.categoryRepository = categoryRepository;
        this.vendorRepository = vendorRepository;
        this.productRepository = productRepository;
        this.inventoryRepository = inventoryRepository;
        this.userRepository = userRepository;
        this.cartRepository = cartRepository;
        this.orderRepository = orderRepository;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        log.info("ShopSphere DevDataSeeder started (idempotent mode)...");

        Map<String, Category> categories = seedCategories();
        Map<String, Vendor> vendors = seedVendors();
        Map<String, Product> products = seedProducts(categories, vendors);
        int inventoryAdded = seedInventory(products);
        Map<String, User> users = seedUsers();
        int cartsAdded = seedCarts(users, products);
        int ordersAdded = seedOrders(users, products);

        log.info(
            "ShopSphere DevDataSeeder finished: categories={}, vendors={}, products={}, "
                + "inventoryAdded={}, users={}, cartsAdded={}, ordersAdded={}",
            categories.size(), vendors.size(), products.size(),
            inventoryAdded, users.size(), cartsAdded, ordersAdded
        );
    }

    private Map<String, Category> seedCategories() {
        List<CategorySeed> seeds = List.of(
            new CategorySeed("Electronics", "Audio devices, peripherals, and everyday consumer electronics."),
            new CategorySeed("Mobiles", "5G smartphones and flagship mobile phones from top brands."),
            new CategorySeed("Laptops", "Thin-and-light, business, and everyday performance laptops."),
            new CategorySeed("Fashion", "Trendy everyday apparel and seasonal fashion essentials."),
            new CategorySeed("Men's Clothing", "Casual shirts, formal wear, and denim styles for men."),
            new CategorySeed("Women's Clothing", "Ethnic kurtis, western dresses, and contemporary styles for women."),
            new CategorySeed("Footwear", "Running shoes, casual sneakers, sports footwear, and sandals."),
            new CategorySeed("Watches", "Analog, digital, classic, and smart wristwatches."),
            new CategorySeed("Home & Kitchen", "Kitchen appliances and modern home essentials."),
            new CategorySeed("Beauty & Personal Care", "Skincare, grooming tools, and personal care products."),
            new CategorySeed("Sports & Fitness", "Cricket, football, yoga, and home workout equipment."),
            new CategorySeed("Accessories", "Chargers, power banks, cables, and mobile accessories.")
        );

        Map<String, Category> byName = new LinkedHashMap<>();
        for (Category existing : categoryRepository.findAll()) {
            byName.put(existing.getName().toLowerCase(), existing);
        }

        int added = 0;
        for (CategorySeed seed : seeds) {
            String key = seed.name().toLowerCase();
            if (!byName.containsKey(key)) {
                Category c = new Category();
                c.setName(seed.name());
                c.setDescription(seed.description());
                c.setActive(true);
                byName.put(key, categoryRepository.save(c));
                added++;
            }
        }
        log.info("Seeded {} new categories (total tracked: {})", added, byName.size());
        return byName;
    }

    private Map<String, Vendor> seedVendors() {
        List<VendorSeed> seeds = List.of(
            new VendorSeed("TechWorld Electronics", "support@techworld.demo", "9876543201",
                "Authorized seller of laptops, headphones, speakers, and computer peripherals.", VendorStatus.ACTIVE),
            new VendorSeed("Fashion Hub", "orders@fashionhub.demo", "9876543202",
                "Curated men's, women's, and unisex everyday apparel across India.", VendorStatus.ACTIVE),
            new VendorSeed("Smart Gadgets Store", "hello@smartgadgets.demo", "9876543203",
                "Fast chargers, power banks, cables, smartwatches, and tech accessories.", VendorStatus.ACTIVE),
            new VendorSeed("Home Essentials", "care@homeessentials.demo", "9876543204",
                "Trusted kitchen appliances and smart home utility products.", VendorStatus.ACTIVE),
            new VendorSeed("Sports Zone", "sales@sportszone.demo", "9876543205",
                "Cricket, football, yoga, and strength training gear for all levels.", VendorStatus.ACTIVE),
            new VendorSeed("Watch World", "info@watchworld.demo", "9876543206",
                "Analog, digital, and classic timepieces with manufacturer warranty.", VendorStatus.ACTIVE),
            new VendorSeed("Mobile Galaxy", "help@mobilegalaxy.demo", "9876543207",
                "Flagship smartphones, mobile covers, and genuine mobile accessories.", VendorStatus.ACTIVE),
            new VendorSeed("Lifestyle Collections", "team@lifestylecoll.demo", "9876543208",
                "Footwear, skincare, grooming, and contemporary lifestyle products.", VendorStatus.ACTIVE)
        );

        Map<String, Vendor> byEmail = new LinkedHashMap<>();
        for (Vendor existing : vendorRepository.findAll()) {
            byEmail.put(existing.getEmail().toLowerCase(), existing);
        }

        int added = 0;
        for (VendorSeed seed : seeds) {
            String key = seed.email().toLowerCase();
            if (!byEmail.containsKey(key)) {
                Vendor v = new Vendor();
                v.setBusinessName(seed.businessName());
                v.setEmail(seed.email());
                v.setPhone(seed.phone());
                v.setDescription(seed.description());
                v.setStatus(seed.status());
                byEmail.put(key, vendorRepository.save(v));
                added++;
            }
        }
        log.info("Seeded {} new vendors (total tracked: {})", added, byEmail.size());
        return byEmail;
    }

    private Map<String, Product> seedProducts(
            Map<String, Category> categories,
            Map<String, Vendor> vendors) {

        List<ProductSeed> seeds = List.of(
            // Mobiles (3)
            new ProductSeed("SS-MOB-001", "Samsung Galaxy S24 Smartphone", "Mobiles", "help@mobilegalaxy.demo",
                "6.2-inch Dynamic AMOLED 2X 120Hz display, 50MP triple camera, 256GB storage, and Galaxy AI features.",
                new BigDecimal("74999.00")),
            new ProductSeed("SS-MOB-002", "Apple iPhone 16", "Mobiles", "help@mobilegalaxy.demo",
                "6.1-inch Super Retina XDR display, A18 chip, 48MP Fusion camera, 128GB storage, and Ceramic Shield.",
                new BigDecimal("79900.00")),
            new ProductSeed("SS-MOB-003", "OnePlus 13R 5G", "Mobiles", "help@mobilegalaxy.demo",
                "6.78-inch LTPO AMOLED display, Snapdragon flagship processor, 6000mAh battery with 80W fast charge.",
                new BigDecimal("42999.00")),

            // Laptops (2)
            new ProductSeed("SS-LAP-001", "HP Pavilion 15 Laptop", "Laptops", "support@techworld.demo",
                "15.6-inch FHD IPS laptop with Intel Core i5, 16GB DDR4 RAM, 512GB NVMe SSD, and backlit keyboard.",
                new BigDecimal("58490.00")),
            new ProductSeed("SS-LAP-002", "Dell Inspiron 14 Laptop", "Laptops", "support@techworld.demo",
                "Compact 14-inch FHD+ laptop with Intel Core i7, 16GB RAM, 512GB SSD, fingerprint reader, and Wi-Fi 6.",
                new BigDecimal("62990.00")),

            // Electronics (3)
            new ProductSeed("SS-ELC-001", "Sony WH-1000XM5 Wireless Headphones", "Electronics", "support@techworld.demo",
                "Industry-leading active noise cancellation, 30-hour battery life, multipoint Bluetooth, and crystal-clear calls.",
                new BigDecimal("29990.00")),
            new ProductSeed("SS-ELC-002", "JBL Flip 6 Bluetooth Speaker", "Electronics", "support@techworld.demo",
                "Portable waterproof IP67 Bluetooth speaker with bold JBL Original Pro Sound and 12-hour playtime.",
                new BigDecimal("11999.00")),
            new ProductSeed("SS-ELC-003", "Logitech MX Master 3S Wireless Mouse", "Electronics", "support@techworld.demo",
                "Ergonomic wireless performance mouse with 8K DPI sensor, quiet clicks, and MagSpeed scrolling.",
                new BigDecimal("8995.00")),

            // Men's Clothing (3)
            new ProductSeed("SS-MEN-001", "Men's Casual Shirt", "Men's Clothing", "orders@fashionhub.demo",
                "Breathable 100% cotton slim-fit casual shirt with buttoned cuffs, ideal for weekend outings.",
                new BigDecimal("1499.00")),
            new ProductSeed("SS-MEN-002", "Formal Shirt", "Men's Clothing", "orders@fashionhub.demo",
                "Crisp wrinkle-resistant cotton-blend formal dress shirt tailored for office and events.",
                new BigDecimal("1999.00")),
            new ProductSeed("SS-MEN-003", "Denim Jeans", "Men's Clothing", "orders@fashionhub.demo",
                "Classic mid-rise stretch denim jeans in dark indigo wash with reinforced 5-pocket styling.",
                new BigDecimal("2299.00")),

            // Women's Clothing (2)
            new ProductSeed("SS-WMN-001", "Women's Kurti", "Women's Clothing", "orders@fashionhub.demo",
                "Soft straight-fit embroidered cotton kurti with three-quarter sleeves for festive and daily wear.",
                new BigDecimal("1299.00")),
            new ProductSeed("SS-WMN-002", "Women's Floral Midi Dress", "Women's Clothing", "orders@fashionhub.demo",
                "Lightweight A-line printed midi dress with waist tie and breathable rayon lining.",
                new BigDecimal("1899.00")),

            // Fashion (2)
            new ProductSeed("SS-FSH-001", "Casual T-Shirt", "Fashion", "orders@fashionhub.demo",
                "Soft combed-cotton crew neck t-shirt with durable ribbed collar and regular unisex fit.",
                new BigDecimal("699.00")),
            new ProductSeed("SS-FSH-002", "Lightweight Bomber Jacket", "Fashion", "orders@fashionhub.demo",
                "Water-repellent zip-up bomber jacket with side pockets and soft inner mesh lining.",
                new BigDecimal("2799.00")),

            // Footwear (4)
            new ProductSeed("SS-FTW-001", "Running Shoes", "Footwear", "team@lifestylecoll.demo",
                "Lightweight breathable mesh running shoes with responsive foam midsole and high-grip outsole.",
                new BigDecimal("3995.00")),
            new ProductSeed("SS-FTW-002", "Casual Sneakers", "Footwear", "team@lifestylecoll.demo",
                "Minimalist low-top white faux-leather sneakers with cushioned insole for all-day comfort.",
                new BigDecimal("2499.00")),
            new ProductSeed("SS-FTW-003", "Sports Shoes", "Footwear", "team@lifestylecoll.demo",
                "High-stability athletic training shoes engineered for gym sessions and outdoor court sports.",
                new BigDecimal("4599.00")),
            new ProductSeed("SS-FTW-004", "Women's Sandals", "Footwear", "team@lifestylecoll.demo",
                "Comfortable cushioned strap sandals with anti-slip sole designed for daily wear.",
                new BigDecimal("1199.00")),

            // Watches (4)
            new ProductSeed("SS-WTC-001", "Fasttrack Digital Watch", "Watches", "info@watchworld.demo",
                "Sporty digital wristwatch with backlight, stopwatch, alarm, and 50m water resistance.",
                new BigDecimal("1995.00")),
            new ProductSeed("SS-WTC-002", "Casio Analog Watch", "Watches", "info@watchworld.demo",
                "Timeless stainless steel analog watch featuring date display and durable mineral glass.",
                new BigDecimal("2495.00")),
            new ProductSeed("SS-WTC-003", "Smart Watch", "Watches", "hello@smartgadgets.demo",
                "1.85-inch AMOLED smartwatch with Bluetooth calling, heart-rate & SpO2 tracking, and 7-day battery.",
                new BigDecimal("3499.00")),
            new ProductSeed("SS-WTC-004", "Classic Men's Watch", "Watches", "info@watchworld.demo",
                "Elegant leather-strap dress watch with minimalist silver dial and precision quartz movement.",
                new BigDecimal("5295.00")),

            // Home & Kitchen (5)
            new ProductSeed("SS-HMK-001", "Mixer Grinder", "Home & Kitchen", "care@homeessentials.demo",
                "Powerful 750W copper-motor mixer grinder with 3 stainless steel jars for grinding and blending.",
                new BigDecimal("3899.00")),
            new ProductSeed("SS-HMK-002", "Electric Kettle", "Home & Kitchen", "care@homeessentials.demo",
                "1.5-litre cordless stainless steel electric kettle with auto shut-off and boil-dry protection.",
                new BigDecimal("1499.00")),
            new ProductSeed("SS-HMK-003", "Microwave Oven", "Home & Kitchen", "care@homeessentials.demo",
                "23L convection microwave oven with auto-cook menus, grill mode, and child safety lock.",
                new BigDecimal("11490.00")),
            new ProductSeed("SS-HMK-004", "Coffee Maker", "Home & Kitchen", "care@homeessentials.demo",
                "600W drip coffee maker with aroma twister, glass carafe, and washable filter basket.",
                new BigDecimal("3299.00")),
            new ProductSeed("SS-HMK-005", "Air Fryer", "Home & Kitchen", "care@homeessentials.demo",
                "4.1L digital rapid-air fryer for crispy meals with up to 90% less oil and 7 preset modes.",
                new BigDecimal("8999.00")),

            // Sports & Fitness (5)
            new ProductSeed("SS-SPT-001", "Cricket Bat", "Sports & Fitness", "sales@sportszone.demo",
                "Full-size Grade-A Kashmir willow cricket bat with balanced pick-up and cushioned rubber grip.",
                new BigDecimal("2499.00")),
            new ProductSeed("SS-SPT-002", "Football", "Sports & Fitness", "sales@sportszone.demo",
                "Size 5 machine-stitched TPU match football with durable butyl bladder for turf and grass.",
                new BigDecimal("899.00")),
            new ProductSeed("SS-SPT-003", "Yoga Mat", "Sports & Fitness", "sales@sportszone.demo",
                "6mm extra-thick anti-slip TPE yoga and exercise mat with convenient carrying strap.",
                new BigDecimal("799.00")),
            new ProductSeed("SS-SPT-004", "Dumbbells", "Sports & Fitness", "sales@sportszone.demo",
                "Pair of hex rubber-coated strength training dumbbells (2 x 5kg) with knurled chrome handles.",
                new BigDecimal("3499.00")),
            new ProductSeed("SS-SPT-005", "Fitness Resistance Bands", "Sports & Fitness", "sales@sportszone.demo",
                "Set of 5 color-coded latex resistance loop bands with travel pouch for full-body workouts.",
                new BigDecimal("599.00")),

            // Beauty & Personal Care (2)
            new ProductSeed("SS-BPC-001", "Vitamin C Face Serum 30ml", "Beauty & Personal Care", "team@lifestylecoll.demo",
                "Daily brightening 10% Vitamin C skincare serum enriched with niacinamide for radiant skin.",
                new BigDecimal("699.00")),
            new ProductSeed("SS-BPC-002", "Cordless Beard Trimmer", "Beauty & Personal Care", "team@lifestylecoll.demo",
                "Rechargeable stainless-steel blade trimmer with 20 length settings and 60-minute runtime.",
                new BigDecimal("1895.00")),

            // Accessories (4)
            new ProductSeed("SS-ACC-001", "Wireless Charger", "Accessories", "hello@smartgadgets.demo",
                "15W Qi-certified fast wireless charging pad with non-slip ring and temperature protection.",
                new BigDecimal("2199.00")),
            new ProductSeed("SS-ACC-002", "Power Bank", "Accessories", "hello@smartgadgets.demo",
                "20000mAh dual-output fast charging power bank with USB-C PD 22.5W and LED battery indicator.",
                new BigDecimal("2199.00")),
            new ProductSeed("SS-ACC-003", "USB-C Cable", "Accessories", "hello@smartgadgets.demo",
                "1.5m braided nylon USB-C to USB-C cable supporting 100W fast charging and 480Mbps data sync.",
                new BigDecimal("499.00")),
            new ProductSeed("SS-ACC-004", "Mobile Cover", "Accessories", "help@mobilegalaxy.demo",
                "Shock-absorbing silicone protective phone cover with microfiber lining and raised camera lip.",
                new BigDecimal("999.00"))
        );

        Map<String, Product> bySku = new LinkedHashMap<>();
        for (Product existing : productRepository.findAll()) {
            bySku.put(existing.getSku().toUpperCase(), existing);
        }

        int added = 0;
        for (ProductSeed seed : seeds) {
            String key = seed.sku().toUpperCase();
            if (!bySku.containsKey(key)) {
                Category category = categories.get(seed.categoryName().toLowerCase());
                Vendor vendor = vendors.get(seed.vendorEmail().toLowerCase());
                if (category == null || vendor == null) {
                    throw new IllegalStateException(
                        "Missing category or vendor for product seed SKU: " + seed.sku());
                }
                Product p = new Product();
                p.setVendor(vendor);
                p.setCategory(category);
                p.setName(seed.name());
                p.setSku(seed.sku());
                p.setDescription(seed.description());
                p.setPrice(seed.price());
                p.setStatus(ProductStatus.ACTIVE);
                bySku.put(key, productRepository.save(p));
                added++;
            }
        }
        log.info("Seeded {} new products (total tracked: {})", added, bySku.size());
        return bySku;
    }

    private int seedInventory(Map<String, Product> products) {
        // Explicit low-stock and out-of-stock SKUs for realistic testing
        Map<String, Integer> quantities = Map.ofEntries(
            Map.entry("SS-MOB-001", 28),
            Map.entry("SS-MOB-002", 3),   // low stock
            Map.entry("SS-MOB-003", 42),
            Map.entry("SS-LAP-001", 18),
            Map.entry("SS-LAP-002", 2),   // low stock
            Map.entry("SS-ELC-001", 35),
            Map.entry("SS-ELC-002", 50),
            Map.entry("SS-ELC-003", 0),   // out of stock
            Map.entry("SS-MEN-001", 80),
            Map.entry("SS-MEN-002", 60),
            Map.entry("SS-MEN-003", 55),
            Map.entry("SS-WMN-001", 70),
            Map.entry("SS-WMN-002", 4),   // low stock
            Map.entry("SS-FSH-001", 120),
            Map.entry("SS-FSH-002", 25),
            Map.entry("SS-FTW-001", 40),
            Map.entry("SS-FTW-002", 45),
            Map.entry("SS-FTW-003", 30),
            Map.entry("SS-FTW-004", 55),
            Map.entry("SS-WTC-001", 38),
            Map.entry("SS-WTC-002", 32),
            Map.entry("SS-WTC-003", 48),
            Map.entry("SS-WTC-004", 15),
            Map.entry("SS-HMK-001", 26),
            Map.entry("SS-HMK-002", 64),
            Map.entry("SS-HMK-003", 0),   // out of stock
            Map.entry("SS-HMK-004", 22),
            Map.entry("SS-HMK-005", 19),
            Map.entry("SS-SPT-001", 20),
            Map.entry("SS-SPT-002", 52),
            Map.entry("SS-SPT-003", 75),
            Map.entry("SS-SPT-004", 3),   // low stock
            Map.entry("SS-SPT-005", 95),
            Map.entry("SS-BPC-001", 85),
            Map.entry("SS-BPC-002", 34),
            Map.entry("SS-ACC-001", 44),
            Map.entry("SS-ACC-002", 62),
            Map.entry("SS-ACC-003", 140),
            Map.entry("SS-ACC-004", 110)
        );

        int added = 0;
        for (Product product : products.values()) {
            if (!inventoryRepository.existsByProduct_Id(product.getId())) {
                Inventory inv = new Inventory();
                inv.setProduct(product);
                inv.setAvailableQuantity(quantities.getOrDefault(product.getSku().toUpperCase(), 25));
                inv.setLowStockThreshold(5);
                inventoryRepository.save(inv);
                added++;
            }
        }
        log.info("Seeded {} new inventory records", added);
        return added;
    }

    private Map<String, User> seedUsers() {
        List<UserSeed> seeds = List.of(
            new UserSeed("Aarav Sharma", "aarav.sharma@shopsphere.demo", UserRole.CUSTOMER),
            new UserSeed("Priya Nair", "priya.nair@shopsphere.demo", UserRole.CUSTOMER),
            new UserSeed("Rohan Verma", "rohan.verma@shopsphere.demo", UserRole.CUSTOMER),
            new UserSeed("Ananya Reddy", "ananya.reddy@shopsphere.demo", UserRole.CUSTOMER),
            new UserSeed("Vikram Patel", "vikram.patel@shopsphere.demo", UserRole.ADMIN)
        );

        Map<String, User> byEmail = new LinkedHashMap<>();
        for (User existing : userRepository.findAll()) {
            byEmail.put(existing.getEmail().toLowerCase(), existing);
        }

        int added = 0;
        for (UserSeed seed : seeds) {
            String key = seed.email().toLowerCase();
            if (!byEmail.containsKey(key)) {
                User u = new User();
                u.setFullName(seed.fullName());
                u.setEmail(seed.email());
                u.setRole(seed.role());
                u.setActive(true);
                byEmail.put(key, userRepository.save(u));
                added++;
            }
        }
        log.info("Seeded {} new users (total tracked: {})", added, byEmail.size());
        return byEmail;
    }

    private int seedCarts(Map<String, User> users, Map<String, Product> products) {
        List<CartSeed> seeds = List.of(
            new CartSeed("aarav.sharma@shopsphere.demo", List.of(
                new CartLineSeed("SS-ELC-002", 1),
                new CartLineSeed("SS-MEN-001", 2),
                new CartLineSeed("SS-ACC-003", 2)
            )),
            new CartSeed("priya.nair@shopsphere.demo", List.of(
                new CartLineSeed("SS-WMN-001", 2),
                new CartLineSeed("SS-BPC-001", 1)
            )),
            new CartSeed("rohan.verma@shopsphere.demo", List.of(
                new CartLineSeed("SS-SPT-003", 1),
                new CartLineSeed("SS-SPT-005", 2)
            ))
        );

        int added = 0;
        for (CartSeed seed : seeds) {
            User user = users.get(seed.userEmail().toLowerCase());
            if (user == null || cartRepository.existsByUser_Id(user.getId())) {
                continue;
            }
            Cart cart = new Cart();
            cart.setUser(user);
            for (CartLineSeed line : seed.lines()) {
                Product p = products.get(line.sku().toUpperCase());
                if (p != null) {
                    CartItem item = new CartItem();
                    item.setProduct(p);
                    item.setQuantity(line.quantity());
                    cart.addItem(item);
                }
            }
            cartRepository.save(cart);
            added++;
        }
        log.info("Seeded {} new carts", added);
        return added;
    }

    private int seedOrders(Map<String, User> users, Map<String, Product> products) {
        List<OrderSeed> seeds = List.of(
            new OrderSeed(
                "SEED-ORDER-001", "SS-DEMO-1001", "aarav.sharma@shopsphere.demo",
                OrderStatus.DELIVERED, PaymentStatus.SUCCESS,
                "Aarav Sharma", "9810011223", "42 MG Road, Indiranagar", "Bengaluru", "560038",
                List.of(
                    new VendorOrderSeed("help@mobilegalaxy.demo", VendorOrderStatus.DELIVERED,
                        List.of(new OrderLineSeed("SS-MOB-001", 1))),
                    new VendorOrderSeed("hello@smartgadgets.demo", VendorOrderStatus.DELIVERED,
                        List.of(new OrderLineSeed("SS-ACC-002", 1), new OrderLineSeed("SS-ACC-003", 2)))
                )
            ),
            new OrderSeed(
                "SEED-ORDER-002", "SS-DEMO-1002", "aarav.sharma@shopsphere.demo",
                OrderStatus.SHIPPED, PaymentStatus.SUCCESS,
                "Aarav Sharma", "9810011223", "42 MG Road, Indiranagar", "Bengaluru", "560038",
                List.of(
                    new VendorOrderSeed("support@techworld.demo", VendorOrderStatus.SHIPPED,
                        List.of(new OrderLineSeed("SS-ELC-001", 1)))
                )
            ),
            new OrderSeed(
                "SEED-ORDER-003", "SS-DEMO-1003", "aarav.sharma@shopsphere.demo",
                OrderStatus.PROCESSING, PaymentStatus.SUCCESS,
                "Aarav Sharma", "9810011223", "42 MG Road, Indiranagar", "Bengaluru", "560038",
                List.of(
                    new VendorOrderSeed("team@lifestylecoll.demo", VendorOrderStatus.PROCESSING,
                        List.of(new OrderLineSeed("SS-FTW-001", 1))),
                    new VendorOrderSeed("orders@fashionhub.demo", VendorOrderStatus.ACCEPTED,
                        List.of(new OrderLineSeed("SS-MEN-003", 1)))
                )
            ),
            new OrderSeed(
                "SEED-ORDER-004", "SS-DEMO-1004", "aarav.sharma@shopsphere.demo",
                OrderStatus.CANCELLED, PaymentStatus.REFUNDED,
                "Aarav Sharma", "9810011223", "42 MG Road, Indiranagar", "Bengaluru", "560038",
                List.of(
                    new VendorOrderSeed("info@watchworld.demo", VendorOrderStatus.CANCELLED,
                        List.of(new OrderLineSeed("SS-WTC-002", 1)))
                )
            ),
            new OrderSeed(
                "SEED-ORDER-005", "SS-DEMO-1005", "priya.nair@shopsphere.demo",
                OrderStatus.CONFIRMED, PaymentStatus.SUCCESS,
                "Priya Nair", "9820033445", "18 Marine Drive, Churchgate", "Mumbai", "400020",
                List.of(
                    new VendorOrderSeed("care@homeessentials.demo", VendorOrderStatus.ACCEPTED,
                        List.of(new OrderLineSeed("SS-HMK-005", 1), new OrderLineSeed("SS-HMK-002", 1)))
                )
            ),
            new OrderSeed(
                "SEED-ORDER-006", "SS-DEMO-1006", "ananya.reddy@shopsphere.demo",
                OrderStatus.PENDING, PaymentStatus.PENDING,
                "Ananya Reddy", "9848055667", "7 Jubilee Hills, Road No 36", "Hyderabad", "500033",
                List.of(
                    new VendorOrderSeed("sales@sportszone.demo", VendorOrderStatus.PENDING,
                        List.of(new OrderLineSeed("SS-SPT-001", 1), new OrderLineSeed("SS-SPT-002", 1))),
                    new VendorOrderSeed("hello@smartgadgets.demo", VendorOrderStatus.PENDING,
                        List.of(new OrderLineSeed("SS-WTC-003", 1)))
                )
            )
        );

        int added = 0;
        for (OrderSeed seed : seeds) {
            if (orderRepository.existsByIdempotencyKey(seed.idempotencyKey())) {
                continue;
            }
            User user = users.get(seed.userEmail().toLowerCase());
            if (user == null) {
                continue;
            }

            Order order = new Order();
            order.setUser(user);
            order.setOrderNumber(seed.orderNumber());
            order.setIdempotencyKey(seed.idempotencyKey());
            order.setOrderStatus(seed.orderStatus());
            order.setPaymentStatus(seed.paymentStatus());
            order.setShippingName(seed.shippingName());
            order.setShippingPhone(seed.shippingPhone());
            order.setShippingAddress(seed.shippingAddress());
            order.setShippingCity(seed.shippingCity());
            order.setShippingPostalCode(seed.shippingPostalCode());
            order.setShippingFee(BigDecimal.ZERO);
            order.setTaxAmount(BigDecimal.ZERO);
            order.setDiscountAmount(BigDecimal.ZERO);

            BigDecimal orderSubtotal = BigDecimal.ZERO;

            for (VendorOrderSeed voSeed : seed.vendorOrders()) {
                VendorOrder vo = new VendorOrder();
                vo.setVendorOrderStatus(voSeed.status());
                BigDecimal voSubtotal = BigDecimal.ZERO;
                Vendor vendorRef = null;

                for (OrderLineSeed line : voSeed.lines()) {
                    Product product = products.get(line.sku().toUpperCase());
                    if (product == null) {
                        continue;
                    }
                    vendorRef = product.getVendor();
                    BigDecimal lineTotal = product.getPrice()
                        .multiply(BigDecimal.valueOf(line.quantity()));

                    OrderItem item = new OrderItem();
                    item.setProduct(product);
                    item.setProductName(product.getName());
                    item.setSku(product.getSku());
                    item.setUnitPrice(product.getPrice());
                    item.setQuantity(line.quantity());
                    item.setLineTotal(lineTotal);

                    vo.addItem(item);
                    voSubtotal = voSubtotal.add(lineTotal);
                }

                if (vendorRef != null) {
                    vo.setVendor(vendorRef);
                    vo.setSubtotal(voSubtotal);
                    order.addVendorOrder(vo);
                    orderSubtotal = orderSubtotal.add(voSubtotal);
                }
            }

            order.setSubtotal(orderSubtotal);
            order.setTotalAmount(orderSubtotal);
            orderRepository.save(order);
            added++;
        }
        log.info("Seeded {} new orders", added);
        return added;
    }

    private record CategorySeed(String name, String description) {}
    private record VendorSeed(String businessName, String email, String phone, String description, VendorStatus status) {}
    private record ProductSeed(String sku, String name, String categoryName, String vendorEmail, String description, BigDecimal price) {}
    private record UserSeed(String fullName, String email, UserRole role) {}
    private record CartLineSeed(String sku, int quantity) {}
    private record CartSeed(String userEmail, List<CartLineSeed> lines) {}
    private record OrderLineSeed(String sku, int quantity) {}
    private record VendorOrderSeed(String vendorEmail, VendorOrderStatus status, List<OrderLineSeed> lines) {}
    private record OrderSeed(
        String idempotencyKey, String orderNumber, String userEmail,
        OrderStatus orderStatus, PaymentStatus paymentStatus,
        String shippingName, String shippingPhone, String shippingAddress,
        String shippingCity, String shippingPostalCode,
        List<VendorOrderSeed> vendorOrders
    ) {}
}
