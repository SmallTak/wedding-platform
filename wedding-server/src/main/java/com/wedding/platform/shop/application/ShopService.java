package com.wedding.platform.shop.application;

import com.wedding.platform.platform.audit.AuditLogService;
import com.wedding.platform.platform.web.ApiException;
import com.wedding.platform.shop.persistence.PointAccount;
import com.wedding.platform.shop.persistence.PointAccountRepository;
import com.wedding.platform.shop.persistence.PointLedger;
import com.wedding.platform.shop.persistence.PointLedgerRepository;
import com.wedding.platform.shop.persistence.ShopProduct;
import com.wedding.platform.shop.persistence.ShopProductImage;
import com.wedding.platform.shop.persistence.ShopProductImageRepository;
import com.wedding.platform.shop.persistence.ShopProductRepository;
import com.wedding.platform.shop.persistence.ShopRedemption;
import com.wedding.platform.shop.persistence.ShopRedemptionRepository;
import com.wedding.platform.shop.web.ShopDtos;
import com.wedding.platform.system.account.persistence.entity.SystemUser;
import com.wedding.platform.system.account.persistence.repository.SystemUserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class ShopService {
    private static final int MAX_IMAGES = 8;
    private static final Pattern IMAGE_PATH = Pattern.compile(
            "^/api/public/media/assets/\\d{4}/(?:0[1-9]|1[0-2])/[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}\\.(?:jpg|png)$");

    private final ShopProductRepository products;
    private final ShopProductImageRepository images;
    private final ShopRedemptionRepository redemptions;
    private final PointAccountRepository accounts;
    private final PointLedgerRepository ledger;
    private final SystemUserRepository users;
    private final AuditLogService audit;

    public ShopService(ShopProductRepository products, ShopProductImageRepository images,
                       ShopRedemptionRepository redemptions, PointAccountRepository accounts,
                       PointLedgerRepository ledger, SystemUserRepository users, AuditLogService audit) {
        this.products = products;
        this.images = images;
        this.redemptions = redemptions;
        this.accounts = accounts;
        this.ledger = ledger;
        this.users = users;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<ShopDtos.ProductResponse> listPublic() {
        return present(products.findAllByStatusAndDeletedFalseOrderBySortOrderAscIdAsc("ACTIVE"));
    }

    @Transactional(readOnly = true)
    public List<ShopDtos.ProductResponse> listAdmin() {
        return present(products.findAllByDeletedFalseOrderBySortOrderAscIdAsc());
    }

    @Transactional(readOnly = true)
    public ShopDtos.ProductResponse publicProduct(long id) {
        ShopProduct product = products.findById(id)
                .filter(item -> !Boolean.TRUE.equals(item.getDeleted()) && "ACTIVE".equals(item.getStatus()))
                .orElseThrow(() -> missing("PRODUCT_NOT_FOUND", "商品不存在或已下架"));
        return product(product);
    }

    @Transactional
    public ShopDtos.ProductResponse create(long operatorId, ShopDtos.ProductRequest request, String ip) {
        ShopProduct product = new ShopProduct();
        apply(product, request);
        product.setCreatedBy(operatorId);
        product.setUpdatedBy(operatorId);
        List<String> paths = normalizeImages(request, true);
        product.setImagePath(paths.isEmpty() ? null : paths.get(0));
        product = products.saveAndFlush(product);
        replaceImages(product, paths);
        audit.record(operatorId, "ADMIN", "SHOP", "CREATE_PRODUCT", "SHOP_PRODUCT", product.getId(), product.getName(), ip);
        return product(product);
    }

    @Transactional
    public ShopDtos.ProductResponse update(long operatorId, long id, ShopDtos.ProductRequest request, String ip) {
        ShopProduct product = products.lock(id).filter(item -> !Boolean.TRUE.equals(item.getDeleted()))
                .orElseThrow(() -> missing("PRODUCT_NOT_FOUND", "商品不存在"));
        if (request.version() == null || !request.version().equals(product.getVersion())) {
            throw conflict("PRODUCT_VERSION_CONFLICT", "商品已被其他人修改，请刷新后再保存");
        }
        apply(product, request);
        product.setUpdatedBy(operatorId);
        List<String> paths = normalizeImages(request, false);
        if (paths != null) product.setImagePath(paths.isEmpty() ? null : paths.get(0));
        product = products.saveAndFlush(product);
        if (paths != null) replaceImages(product, paths);
        audit.record(operatorId, "ADMIN", "SHOP", "UPDATE_PRODUCT", "SHOP_PRODUCT", id, product.getName(), ip);
        return product(product);
    }

    @Transactional
    public void delete(long operatorId, long id, long version, String ip) {
        ShopProduct product = products.lock(id).filter(item -> !Boolean.TRUE.equals(item.getDeleted()))
                .orElseThrow(() -> missing("PRODUCT_NOT_FOUND", "商品不存在"));
        if (!Long.valueOf(version).equals(product.getVersion())) {
            throw conflict("PRODUCT_VERSION_CONFLICT", "商品已被其他人修改，请刷新后再保存");
        }
        product.setDeleted(true);
        product.setDeletedAt(Instant.now());
        product.setStatus("DISABLED");
        product.setUpdatedBy(operatorId);
        products.saveAndFlush(product);
        audit.record(operatorId, "ADMIN", "SHOP", "DELETE_PRODUCT", "SHOP_PRODUCT", id, product.getName(), ip);
    }

    @Transactional(readOnly = true)
    public List<ShopDtos.BalanceResponse> balances() {
        return accounts.findAll().stream()
                .map(account -> new ShopDtos.BalanceResponse(account.getUserId(), account.getBalance()))
                .toList();
    }

    @Transactional(readOnly = true)
    public ShopDtos.BalanceResponse balance(long userId) {
        return new ShopDtos.BalanceResponse(userId, accounts.findById(userId).map(PointAccount::getBalance).orElse(0));
    }

    @Transactional(readOnly = true)
    public List<ShopDtos.LedgerEntry> ledger(long userId) {
        return ledger.findAllByUserIdOrderByCreatedAtDescIdDesc(userId).stream()
                .map(entry -> new ShopDtos.LedgerEntry(
                        entry.getId(), entry.getDelta(), entry.getBalanceAfter(), entry.getReason(),
                        entry.getVoucherPath(), entry.getCreatedAt()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ShopDtos.AdminLedgerEntry> adminLedger() {
        List<PointLedger> entries = ledger.findAllByOrderByCreatedAtDescIdDesc();
        Map<Long, SystemUser> people = users.findAllById(entries.stream().map(PointLedger::getUserId).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(SystemUser::getId, Function.identity()));
        return entries.stream().map(entry -> toAdminLedger(entry, people.get(entry.getUserId()))).toList();
    }

    @Transactional
    public ShopDtos.BalanceResponse adjust(long operatorId, long userId, int delta, String reason, String voucherPath, String ip) {
        if (delta == 0) throw invalid("POINT_DELTA_INVALID", "积分变动不能为 0");
        String voucher = blankToNull(voucherPath);
        if (delta > 0 && voucher == null) {
            throw invalid("POINT_VOUCHER_REQUIRED", "下发积分必须上传凭证图片（如支付凭证）");
        }
        if (voucher != null && !IMAGE_PATH.matcher(voucher).matches()) {
            throw invalid("POINT_VOUCHER_INVALID", "凭证图片需要先上传后再保存");
        }
        SystemUser customer = customer(userId);
        PointAccount account = lockAccount(userId);
        long next = (long) account.getBalance() + delta;
        if (next < 0 || next > Integer.MAX_VALUE) throw invalid("POINT_BALANCE_INVALID", "积分不足，不能减成负数");
        account.setBalance((int) next);
        account.setUpdatedAt(Instant.now());
        accounts.saveAndFlush(account);
        writeLedger(userId, delta, account.getBalance(), reason.trim(), operatorId, voucher);
        audit.record(operatorId, "ADMIN", "SHOP", "ADJUST_POINTS", "USER", userId, reason.trim(), ip);
        return new ShopDtos.BalanceResponse(customer.getId(), account.getBalance());
    }

    /**
     * 系统奖励积分（如首次收藏奖励）：不需要凭证，同一 reason 只发一次。
     * 返回 true 表示本次实际发放，false 表示此前已发过。
     */
    @Transactional
    public boolean grantSystemReward(long userId, int delta, String reason) {
        if (delta <= 0) throw invalid("POINT_DELTA_INVALID", "奖励积分必须大于 0");
        String normalizedReason = reason.trim();
        if (ledger.existsByUserIdAndReason(userId, normalizedReason)) return false;
        customer(userId);
        PointAccount account = lockAccount(userId);
        long next = (long) account.getBalance() + delta;
        if (next > Integer.MAX_VALUE) throw invalid("POINT_BALANCE_INVALID", "积分余额超出上限");
        account.setBalance((int) next);
        account.setUpdatedAt(Instant.now());
        accounts.saveAndFlush(account);
        writeLedger(userId, delta, account.getBalance(), normalizedReason, userId);
        return true;
    }

    @Transactional
    public ShopDtos.RedemptionResponse redeem(long userId, long productId) {
        customer(userId);
        ShopProduct product = products.lock(productId).filter(item -> !Boolean.TRUE.equals(item.getDeleted()))
                .orElseThrow(() -> missing("PRODUCT_NOT_FOUND", "商品不存在"));
        if (!"ACTIVE".equals(product.getStatus())) throw invalid("PRODUCT_UNAVAILABLE", "商品已下架");
        if (product.getStock() < 1) throw conflict("OUT_OF_STOCK", "商品库存不足");
        PointAccount account = lockAccount(userId);
        if (account.getBalance() < product.getPointsPrice()) throw conflict("INSUFFICIENT_POINTS", "积分不足");
        product.setStock(product.getStock() - 1);
        product.setUpdatedBy(userId);
        account.setBalance(account.getBalance() - product.getPointsPrice());
        account.setUpdatedAt(Instant.now());
        products.saveAndFlush(product);
        accounts.saveAndFlush(account);
        writeLedger(userId, -product.getPointsPrice(), account.getBalance(), "兑换 " + product.getName(), userId);
        ShopRedemption redemption = new ShopRedemption();
        redemption.setOrderNo(code("ZX", 10));
        redemption.setPickupCode(code("", 8));
        redemption.setUserId(userId);
        redemption.setProductId(product.getId());
        redemption.setProductName(product.getName());
        redemption.setPointsCost(product.getPointsPrice());
        redemption.setStatus(ShopRedemption.Status.PENDING_PICKUP);
        redemption.setCreatedBy(userId);
        redemption.setUpdatedBy(userId);
        return redemption(redemptions.saveAndFlush(redemption));
    }

    @Transactional(readOnly = true)
    public List<ShopDtos.RedemptionResponse> listForUser(long userId) {
        return redemptions.findAllByUserIdAndDeletedFalseOrderByCreatedAtDesc(userId).stream().map(this::redemption).toList();
    }

    @Transactional(readOnly = true)
    public List<ShopDtos.RedemptionResponse> listAll() {
        return redemptions.findAllByDeletedFalseOrderByCreatedAtDesc().stream().map(this::redemption).toList();
    }

    @Transactional
    public ShopDtos.RedemptionResponse verify(long operatorId, long id, String ip) {
        ShopRedemption redemption = pending(id);
        redemption.setStatus(ShopRedemption.Status.REDEEMED);
        redemption.setRedeemedAt(Instant.now());
        redemption.setRedeemedBy(operatorId);
        redemption.setUpdatedBy(operatorId);
        audit.record(operatorId, "ADMIN", "SHOP", "VERIFY_REDEMPTION", "SHOP_REDEMPTION", id, redemption.getPickupCode(), ip);
        return redemption(redemptions.saveAndFlush(redemption));
    }

    @Transactional
    public ShopDtos.RedemptionResponse cancel(long operatorId, long id, boolean ownerOnly, String ip) {
        ShopRedemption redemption = pending(id);
        if (ownerOnly && !redemption.getUserId().equals(operatorId)) {
            throw missing("REDEMPTION_NOT_FOUND", "兑换单不存在");
        }
        ShopProduct product = products.lock(redemption.getProductId())
                .orElseThrow(() -> missing("PRODUCT_NOT_FOUND", "商品不存在"));
        PointAccount account = lockAccount(redemption.getUserId());
        product.setStock(product.getStock() + 1);
        product.setUpdatedBy(operatorId);
        account.setBalance(account.getBalance() + redemption.getPointsCost());
        account.setUpdatedAt(Instant.now());
        products.saveAndFlush(product);
        accounts.saveAndFlush(account);
        writeLedger(redemption.getUserId(), redemption.getPointsCost(), account.getBalance(),
                "取消兑换 " + redemption.getProductName(), operatorId);
        redemption.setStatus(ShopRedemption.Status.CANCELLED);
        redemption.setCancelledAt(Instant.now());
        redemption.setUpdatedBy(operatorId);
        audit.record(operatorId, ownerOnly ? "CUSTOMER" : "ADMIN", "SHOP", "CANCEL_REDEMPTION",
                "SHOP_REDEMPTION", id, redemption.getPickupCode(), ip);
        return redemption(redemptions.saveAndFlush(redemption));
    }

    public String imagePath(String fileName) {
        YearMonth month = YearMonth.now(ZoneOffset.UTC);
        return "assets/" + month.getYear() + "/" + String.format("%02d", month.getMonthValue()) + "/" + fileName;
    }

    private ShopRedemption pending(long id) {
        ShopRedemption redemption = redemptions.lock(id)
                .orElseThrow(() -> missing("REDEMPTION_NOT_FOUND", "兑换单不存在"));
        if (redemption.getStatus() != ShopRedemption.Status.PENDING_PICKUP) {
            throw conflict("REDEMPTION_CLOSED", "这张兑换单已经处理过");
        }
        return redemption;
    }

    private PointAccount lockAccount(long userId) {
        return accounts.lock(userId).orElseGet(() -> {
            PointAccount created = new PointAccount();
            created.setUserId(userId);
            created.setBalance(0);
            created.setUpdatedAt(Instant.now());
            return accounts.saveAndFlush(created);
        });
    }

    private void writeLedger(long userId, int delta, int balanceAfter, String reason, long operatorId) {
        writeLedger(userId, delta, balanceAfter, reason, operatorId, null);
    }

    private void writeLedger(long userId, int delta, int balanceAfter, String reason, long operatorId, String voucherPath) {
        PointLedger entry = new PointLedger();
        entry.setUserId(userId);
        entry.setDelta(delta);
        entry.setBalanceAfter(balanceAfter);
        entry.setReason(reason);
        entry.setOperatorId(operatorId);
        entry.setVoucherPath(voucherPath);
        entry.setCreatedAt(Instant.now());
        ledger.save(entry);
    }

    private SystemUser customer(long userId) {
        SystemUser user = users.findById(userId).filter(item -> !Boolean.TRUE.equals(item.getDeleted()))
                .orElseThrow(() -> missing("CUSTOMER_NOT_FOUND", "用户不存在"));
        if (!"CUSTOMER".equals(user.getAccountType()) || !"ACTIVE".equals(user.getAccountStatus())) {
            throw invalid("CUSTOMER_UNAVAILABLE", "只能给正常使用的小程序用户配置积分");
        }
        return user;
    }

    private String code(String prefix, int digits) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int attempt = 0; attempt < 8; attempt++) {
            StringBuilder value = new StringBuilder(prefix);
            for (int i = 0; i < digits; i++) value.append(random.nextInt(10));
            String candidate = value.toString();
            boolean taken = prefix.isEmpty() ? redemptions.existsByPickupCode(candidate) : redemptions.existsByOrderNo(candidate);
            if (!taken) return candidate;
        }
        throw conflict("CODE_EXHAUSTED", "暂时无法生成取货码，请重试");
    }

    private void apply(ShopProduct product, ShopDtos.ProductRequest request) {
        product.setName(request.name().trim());
        product.setSubtitle(text(request.subtitle(), product.getSubtitle()));
        product.setSummary(text(request.summary(), product.getSummary()));
        product.setDescription(text(request.description(), product.getDescription()));
        product.setSpecification(text(request.specification(), product.getSpecification()));
        product.setUsageNote(text(request.usageNote(), product.getUsageNote()));
        product.setPointsPrice(request.pointsPrice());
        product.setStock(request.stock());
        product.setSortOrder(request.sortOrder());
        product.setStatus(request.status() == null ? "ACTIVE" : request.status());
    }

    private List<String> normalizeImages(ShopDtos.ProductRequest request, boolean creating) {
        if (request.imagePaths() == null && !StringUtils.hasText(request.imagePath())) {
            return creating ? List.of() : null;
        }
        List<String> source = request.imagePaths();
        if (source == null) {
            source = List.of(request.imagePath());
        }
        if (source.size() > MAX_IMAGES) {
            throw invalid("PRODUCT_IMAGE_INVALID", "商品图片最多 8 张");
        }
        List<String> paths = new ArrayList<>();
        for (String raw : source) {
            String path = blankToNull(raw);
            if (path == null) continue;
            if (!IMAGE_PATH.matcher(path).matches()) {
                throw invalid("PRODUCT_IMAGE_INVALID", "商品图片需要先上传后再保存");
            }
            if (!paths.contains(path)) paths.add(path);
        }
        if (paths.size() > MAX_IMAGES) {
            throw invalid("PRODUCT_IMAGE_INVALID", "商品图片最多 8 张");
        }
        return paths;
    }

    private void replaceImages(ShopProduct product, List<String> paths) {
        images.deleteByProductId(product.getId());
        images.flush();
        int order = 0;
        for (String path : paths) {
            ShopProductImage image = new ShopProductImage();
            image.setProductId(product.getId());
            image.setImagePath(path);
            image.setSortOrder(order++);
            images.save(image);
        }
        images.flush();
    }

    private List<ShopDtos.ProductResponse> present(List<ShopProduct> items) {
        if (items.isEmpty()) return List.of();
        Map<Long, List<String>> galleries = new HashMap<>();
        List<Long> ids = items.stream().map(ShopProduct::getId).toList();
        for (ShopProductImage image : images.findAllByProductIdInOrderBySortOrderAscIdAsc(ids)) {
            galleries.computeIfAbsent(image.getProductId(), key -> new ArrayList<>()).add(image.getImagePath());
        }
        return items.stream().map(item -> toResponse(item, galleries.getOrDefault(item.getId(), List.of()))).toList();
    }

    private ShopDtos.ProductResponse product(ShopProduct product) {
        List<String> gallery = images.findAllByProductIdOrderBySortOrderAscIdAsc(product.getId()).stream()
                .map(ShopProductImage::getImagePath).toList();
        return toResponse(product, gallery);
    }

    private ShopDtos.ProductResponse toResponse(ShopProduct product, List<String> gallery) {
        List<String> paths = gallery == null || gallery.isEmpty()
                ? (product.getImagePath() == null ? List.of() : List.of(product.getImagePath()))
                : gallery;
        return new ShopDtos.ProductResponse(
                product.getId(), product.getName(), product.getSubtitle(), product.getSummary(),
                product.getDescription(), product.getSpecification(), product.getUsageNote(),
                paths.isEmpty() ? null : paths.get(0), paths,
                product.getPointsPrice(), product.getStock(), product.getStatus(), product.getSortOrder(),
                product.getVersion() == null ? 0L : product.getVersion());
    }

    private ShopDtos.AdminLedgerEntry toAdminLedger(PointLedger entry, SystemUser user) {
        String name = user == null || !StringUtils.hasText(user.getDisplayName()) ? "" : user.getDisplayName().trim();
        String mobile = user == null || user.getMobile() == null ? "" : user.getMobile();
        String avatar = user == null || !StringUtils.hasText(user.getAvatarPath()) ? null : user.getAvatarPath();
        return new ShopDtos.AdminLedgerEntry(
                entry.getId(), entry.getUserId(), name, mobile, avatar,
                entry.getDelta(), entry.getBalanceAfter(), entry.getReason(), entry.getVoucherPath(), entry.getCreatedAt());
    }

    private ShopDtos.RedemptionResponse redemption(ShopRedemption redemption) {
        SystemUser user = users.findById(redemption.getUserId()).orElse(null);
        String name = user == null ? "" : (StringUtils.hasText(user.getDisplayName()) ? user.getDisplayName() : user.getMobile());
        return new ShopDtos.RedemptionResponse(redemption.getId(), redemption.getOrderNo(), redemption.getPickupCode(),
                redemption.getUserId(), name, redemption.getProductId(), redemption.getProductName(),
                redemption.getPointsCost(), redemption.getStatus().name(), redemption.getCreatedAt(), redemption.getRedeemedAt());
    }

    private String blankToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String text(String incoming, String current) {
        return incoming == null ? current : blankToNull(incoming);
    }

    private ApiException invalid(String code, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, code, message);
    }

    private ApiException conflict(String code, String message) {
        return new ApiException(HttpStatus.CONFLICT, code, message);
    }

    private ApiException missing(String code, String message) {
        return new ApiException(HttpStatus.NOT_FOUND, code, message);
    }
}
