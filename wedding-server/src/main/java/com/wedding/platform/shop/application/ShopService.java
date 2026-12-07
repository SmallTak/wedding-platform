package com.wedding.platform.shop.application;

import com.wedding.platform.platform.audit.AuditLogService;
import com.wedding.platform.platform.web.ApiException;
import com.wedding.platform.platform.web.PageResponse;
import com.wedding.platform.shop.persistence.PointAccount;
import com.wedding.platform.shop.persistence.PointAccountRepository;
import com.wedding.platform.shop.persistence.PointLedger;
import com.wedding.platform.shop.persistence.PointLedgerRepository;
import com.wedding.platform.shop.persistence.ShopCategory;
import com.wedding.platform.shop.persistence.ShopCategoryRepository;
import com.wedding.platform.shop.persistence.ShopProduct;
import com.wedding.platform.shop.persistence.ShopProductImage;
import com.wedding.platform.shop.persistence.ShopProductImageRepository;
import com.wedding.platform.shop.persistence.ShopProductRepository;
import com.wedding.platform.shop.persistence.ShopProductVariant;
import com.wedding.platform.shop.persistence.ShopProductVariantRepository;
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

/** 商城业务服务，处理商城相关业务逻辑。 */
@Service
public class ShopService {
    private static final int MAX_IMAGES = 8;
    private static final int MAX_DETAIL_IMAGES = 12;
    private static final int MAX_VARIANTS = 20;
    private static final Pattern IMAGE_PATH = Pattern.compile(
            "^/api/public/media/assets/\\d{4}/(?:0[1-9]|1[0-2])/[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}\\.(?:jpg|png)$");

    private final ShopProductRepository products;
    private final ShopProductImageRepository images;
    private final ShopCategoryRepository categories;
    private final ShopProductVariantRepository variants;
    private final ShopRedemptionRepository redemptions;
    private final PointAccountRepository accounts;
    private final PointLedgerRepository ledger;
    private final SystemUserRepository users;
    private final AuditLogService audit;

    /**
     * 构造商城服务。
     *
     * @param products 商品
     * @param images 图片
     * @param categories 分类
     * @param variants 规格
     * @param redemptions 商城兑换仓储
     * @param accounts 账号
     * @param ledger 流水
     * @param users 系统用户仓储
     * @param audit 审计日志服务
     */
    public ShopService(ShopProductRepository products, ShopProductImageRepository images,
                       ShopCategoryRepository categories, ShopProductVariantRepository variants,
                       ShopRedemptionRepository redemptions, PointAccountRepository accounts,
                       PointLedgerRepository ledger, SystemUserRepository users, AuditLogService audit) {
        this.products = products;
        this.images = images;
        this.categories = categories;
        this.variants = variants;
        this.redemptions = redemptions;
        this.accounts = accounts;
        this.ledger = ledger;
        this.users = users;
        this.audit = audit;
    }

    /**
     * 分页查询公开商城。
     *
     * @param categoryId 分类ID
     * @return 商品响应列表
     */
    @Transactional(readOnly = true)
    public List<ShopDtos.ProductResponse> listPublic(Long categoryId) {
        List<ShopProduct> items = categoryId == null
                ? products.findAllByStatusAndDeletedFalseOrderBySortOrderAscIdAsc("ACTIVE")
                : products.findAllByStatusAndCategoryIdAndDeletedFalseOrderBySortOrderAscIdAsc("ACTIVE", categoryId);
        return present(items);
    }

    /**
     * 分页查询公开分类。
     *
     * @return 分类响应列表
     */
    @Transactional(readOnly = true)
    public List<ShopDtos.CategoryResponse> listPublicCategories() {
        return presentCategories(categories.findAllByStatusAndDeletedFalseOrderBySortOrderAscIdAsc("ACTIVE"));
    }

    /**
     * 分页查询管理端分类。
     *
     * @return 分类响应列表
     */
    @Transactional(readOnly = true)
    public List<ShopDtos.CategoryResponse> listAdminCategories() {
        return presentCategories(categories.findAllByDeletedFalseOrderBySortOrderAscIdAsc());
    }

    /**
     * 创建分类。
     *
     * @param operatorId operatorID
     * @param request 分类请求参数
     * @param ip IP地址
     * @return 分类响应
     */
    @Transactional
    public ShopDtos.CategoryResponse createCategory(long operatorId, ShopDtos.CategoryRequest request, String ip) {
        ShopCategory category = new ShopCategory();
        category.setName(request.name().trim());
        category.setSortOrder(request.sortOrder());
        category.setStatus(request.status() == null ? "ACTIVE" : request.status());
        category.setCreatedBy(operatorId);
        category.setUpdatedBy(operatorId);
        category = categories.saveAndFlush(category);
        audit.record(operatorId, "ADMIN", "SHOP", "CREATE_CATEGORY", "SHOP_CATEGORY", category.getId(), category.getName(), ip);
        return toCategoryResponse(category);
    }

    /**
     * 更新分类。
     *
     * @param operatorId operatorID
     * @param id ID
     * @param request 分类请求参数
     * @param ip IP地址
     * @return 分类响应
     */
    @Transactional
    public ShopDtos.CategoryResponse updateCategory(long operatorId, long id, ShopDtos.CategoryRequest request, String ip) {
        ShopCategory category = categories.lock(id).filter(item -> !Boolean.TRUE.equals(item.getDeleted()))
                .orElseThrow(() -> missing("CATEGORY_NOT_FOUND", "分类不存在"));
        if (request.version() == null || !request.version().equals(category.getVersion())) {
            throw conflict("CATEGORY_VERSION_CONFLICT", "分类已被其他人修改，请刷新后再保存");
        }
        category.setName(request.name().trim());
        category.setSortOrder(request.sortOrder());
        category.setStatus(request.status() == null ? "ACTIVE" : request.status());
        category.setUpdatedBy(operatorId);
        category = categories.saveAndFlush(category);
        audit.record(operatorId, "ADMIN", "SHOP", "UPDATE_CATEGORY", "SHOP_CATEGORY", id, category.getName(), ip);
        return toCategoryResponse(category);
    }

    /**
     * 删除分类。
     *
     * @param operatorId operatorID
     * @param id ID
     * @param version 版本号
     * @param ip IP地址
     */
    @Transactional
    public void deleteCategory(long operatorId, long id, long version, String ip) {
        ShopCategory category = categories.lock(id).filter(item -> !Boolean.TRUE.equals(item.getDeleted()))
                .orElseThrow(() -> missing("CATEGORY_NOT_FOUND", "分类不存在"));
        if (!Long.valueOf(version).equals(category.getVersion())) {
            throw conflict("CATEGORY_VERSION_CONFLICT", "分类已被其他人修改，请刷新后再保存");
        }
        List<ShopProduct> inCategory = products.findAllByCategoryIdAndDeletedFalse(id);
        if (!inCategory.isEmpty()) {
            ShopCategory fallback = categories.findAllByDeletedFalseOrderBySortOrderAscIdAsc().stream()
                    .filter(item -> !item.getId().equals(id)).findFirst()
                    .orElseThrow(() -> invalid("CATEGORY_IN_USE", "分类下还有商品，请先把商品移到其他分类"));
            for (ShopProduct product : inCategory) {
                product.setCategoryId(fallback.getId());
                product.setUpdatedBy(operatorId);
                products.save(product);
            }
            products.flush();
        }
        category.setDeleted(true);
        category.setDeletedAt(Instant.now());
        category.setStatus("DISABLED");
        category.setUpdatedBy(operatorId);
        categories.saveAndFlush(category);
        audit.record(operatorId, "ADMIN", "SHOP", "DELETE_CATEGORY", "SHOP_CATEGORY", id, category.getName(), ip);
    }

    private List<ShopDtos.CategoryResponse> presentCategories(List<ShopCategory> items) {
        return items.stream().map(this::toCategoryResponse).toList();
    }

    private ShopDtos.CategoryResponse toCategoryResponse(ShopCategory category) {
        return new ShopDtos.CategoryResponse(category.getId(), category.getName(), category.getSortOrder(),
                category.getStatus(), products.countByCategoryIdAndDeletedFalse(category.getId()),
                category.getVersion() == null ? 0L : category.getVersion());
    }

    private ShopCategory resolveCategory(Long categoryId) {
        if (categoryId != null) {
            return categories.findById(categoryId).filter(item -> !Boolean.TRUE.equals(item.getDeleted()))
                    .orElseThrow(() -> invalid("CATEGORY_NOT_FOUND", "所选分类不存在，请刷新后再保存"));
        }
        return categories.findFirstByDeletedFalseOrderBySortOrderAscIdAsc()
                .orElseThrow(() -> invalid("CATEGORY_NOT_FOUND", "还没有商品分类，请先建分类"));
    }

    /**
     * 分页查询管理端商城。
     *
     * @return 商品响应列表
     */
    @Transactional(readOnly = true)
    public List<ShopDtos.ProductResponse> listAdmin() {
        return present(products.findAllByDeletedFalseOrderBySortOrderAscIdAsc());
    }

    /**
     * 分页查询管理端Paged。
     *
     * @param keyword 搜索关键词
     * @param categoryId 分类ID
     * @param status 状态
     * @param page 页码（从 0 开始）
     * @param size 每页条数
     * @return 商品响应分页结果
     */
    @Transactional(readOnly = true)
    public PageResponse<ShopDtos.ProductResponse> listAdminPaged(String keyword, Long categoryId, String status, int page, int size) {
        List<ShopDtos.ProductResponse> filtered = listAdmin().stream()
                .filter(product -> categoryId == null || categoryId.equals(product.categoryId()))
                .filter(product -> status == null || status.isBlank() || status.equals(product.status()))
                .filter(product -> PageResponse.matches(keyword, product.name(), product.subtitle(),
                        product.summary(), product.categoryName()))
                .toList();
        return PageResponse.of(filtered, page, size);
    }

    /**
     * 查询公开商品。
     *
     * @param id ID
     * @return 商品响应
     */
    @Transactional(readOnly = true)
    public ShopDtos.ProductResponse publicProduct(long id) {
        ShopProduct product = products.findById(id)
                .filter(item -> !Boolean.TRUE.equals(item.getDeleted()) && "ACTIVE".equals(item.getStatus()))
                .orElseThrow(() -> missing("PRODUCT_NOT_FOUND", "商品不存在或已下架"));
        return product(product);
    }

    /**
     * 创建商城。
     *
     * @param operatorId operatorID
     * @param request 商品请求参数
     * @param ip IP地址
     * @return 商品响应
     */
    @Transactional
    public ShopDtos.ProductResponse create(long operatorId, ShopDtos.ProductRequest request, String ip) {
        ShopProduct product = new ShopProduct();
        apply(product, request);
        product.setCreatedBy(operatorId);
        product.setUpdatedBy(operatorId);
        List<String> paths = normalizeImages(request, true);
        requireMainImage(product, paths);
        List<String> detailPaths = normalizeDetailImages(request, true);
        product.setImagePath(paths.isEmpty() ? null : paths.get(0));
        product = products.saveAndFlush(product);
        replaceImages(product, paths, detailPaths);
        replaceVariants(product, request.variants() == null ? List.of() : request.variants(), operatorId);
        audit.record(operatorId, "ADMIN", "SHOP", "CREATE_PRODUCT", "SHOP_PRODUCT", product.getId(), product.getName(), ip);
        return product(product);
    }

    /**
     * 更新商城。
     *
     * @param operatorId operatorID
     * @param id ID
     * @param request 商品请求参数
     * @param ip IP地址
     * @return 商品响应
     */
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
        requireMainImage(product, paths);
        List<String> detailPaths = normalizeDetailImages(request, false);
        if (paths != null) product.setImagePath(paths.isEmpty() ? null : paths.get(0));
        product = products.saveAndFlush(product);
        if (paths != null || detailPaths != null) replaceImages(product, paths, detailPaths);
        if (request.variants() != null) replaceVariants(product, request.variants(), operatorId);
        audit.record(operatorId, "ADMIN", "SHOP", "UPDATE_PRODUCT", "SHOP_PRODUCT", id, product.getName(), ip);
        return product(product);
    }

    /**
     * 删除商城。
     *
     * @param operatorId operatorID
     * @param id ID
     * @param version 版本号
     * @param ip IP地址
     */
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

    /**
     * 更新状态。
     *
     * @param operatorId operatorID
     * @param id ID
     * @param request 商品状态请求参数
     * @param ip IP地址
     * @return 商品响应
     */
    @Transactional
    public ShopDtos.ProductResponse updateStatus(long operatorId, long id, ShopDtos.ProductStatusRequest request, String ip) {
        ShopProduct product = products.lock(id).filter(item -> !Boolean.TRUE.equals(item.getDeleted()))
                .orElseThrow(() -> missing("PRODUCT_NOT_FOUND", "商品不存在"));
        if (request.version() != null && !request.version().equals(product.getVersion())) {
            throw conflict("PRODUCT_VERSION_CONFLICT", "商品已被其他人修改，请刷新后再保存");
        }
        if ("ACTIVE".equals(request.status())) requireMainImage(product, null);
        product.setStatus(request.status());
        product.setUpdatedBy(operatorId);
        product = products.saveAndFlush(product);
        audit.record(operatorId, "ADMIN", "SHOP", "UPDATE_PRODUCT_STATUS", "SHOP_PRODUCT", id, request.status(), ip);
        return product(product);
    }

    /**
     * 商城相关操作。
     *
     * @return 余额响应列表
     */
    @Transactional(readOnly = true)
    public List<ShopDtos.BalanceResponse> balances() {
        return accounts.findAll().stream()
                .map(account -> new ShopDtos.BalanceResponse(account.getUserId(), account.getBalance()))
                .toList();
    }

    /**
     * 查询余额。
     *
     * @param userId 用户ID
     * @return 余额响应
     */
    @Transactional(readOnly = true)
    public ShopDtos.BalanceResponse balance(long userId) {
        return new ShopDtos.BalanceResponse(userId, accounts.findById(userId).map(PointAccount::getBalance).orElse(0));
    }

    /**
     * 查询流水。
     *
     * @param userId 用户ID
     * @return 流水Entry列表
     */
    @Transactional(readOnly = true)
    public List<ShopDtos.LedgerEntry> ledger(long userId) {
        return ledger.findAllByUserIdOrderByCreatedAtDescIdDesc(userId).stream()
                .map(entry -> new ShopDtos.LedgerEntry(
                        entry.getId(), entry.getDelta(), entry.getBalanceAfter(), entry.getReason(),
                        entry.getVoucherPath(), entry.getCreatedAt()))
                .toList();
    }

    /**
     * 查询管理端流水。
     *
     * @return 管理端流水Entry列表
     */
    @Transactional(readOnly = true)
    public List<ShopDtos.AdminLedgerEntry> adminLedger() {
        List<PointLedger> entries = ledger.findAllByOrderByCreatedAtDescIdDesc();
        Map<Long, SystemUser> people = users.findAllById(entries.stream().map(PointLedger::getUserId).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(SystemUser::getId, Function.identity()));
        return entries.stream().map(entry -> toAdminLedger(entry, people.get(entry.getUserId()))).toList();
    }

    /**
     * 查询管理端流水Paged。
     *
     * @param keyword 搜索关键词
     * @param page 页码（从 0 开始）
     * @param size 每页条数
     * @return 管理端流水Entry分页结果
     */
    @Transactional(readOnly = true)
    public PageResponse<ShopDtos.AdminLedgerEntry> adminLedgerPaged(String keyword, int page, int size) {
        List<ShopDtos.AdminLedgerEntry> filtered = adminLedger().stream()
                .filter(entry -> PageResponse.matches(keyword, entry.customerName(), entry.mobile(), entry.reason()))
                .toList();
        return PageResponse.of(filtered, page, size);
    }

    /**
     * 调整商城。
     *
     * @param operatorId operatorID
     * @param userId 用户ID
     * @param delta 整型数值
     * @param reason 原因说明
     * @param voucherPath 凭证路径
     * @param ip IP地址
     * @return 余额响应
     */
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

    /**
     * 兑换商城。
     *
     * @param userId 用户ID
     * @param productId 商品ID
     * @return 兑换响应
     */
    @Transactional
    public ShopDtos.RedemptionResponse redeem(long userId, long productId) {
        customer(userId);
        ShopProduct product = products.lock(productId).filter(item -> !Boolean.TRUE.equals(item.getDeleted()))
                .orElseThrow(() -> missing("PRODUCT_NOT_FOUND", "商品不存在"));
        if (!"ACTIVE".equals(product.getStatus())) throw invalid("PRODUCT_UNAVAILABLE", "商品已下架");
        throw conflict("REDEEM_OFFLINE", "积分请到店兑换，由店员在客户账号扣减");
    }

    /**
     * 分页查询用于用户。
     *
     * @param userId 用户ID
     * @return 兑换响应列表
     */
    @Transactional(readOnly = true)
    public List<ShopDtos.RedemptionResponse> listForUser(long userId) {
        return redemptions.findAllByUserIdAndDeletedFalseOrderByCreatedAtDesc(userId).stream().map(this::redemption).toList();
    }

    /**
     * 分页查询全部商城。
     *
     * @return 兑换响应列表
     */
    @Transactional(readOnly = true)
    public List<ShopDtos.RedemptionResponse> listAll() {
        return redemptions.findAllByDeletedFalseOrderByCreatedAtDesc().stream().map(this::redemption).toList();
    }

    /**
     * 分页查询RedemptionsPaged。
     *
     * @param keyword 搜索关键词
     * @param page 页码（从 0 开始）
     * @param size 每页条数
     * @return 兑换响应分页结果
     */
    @Transactional(readOnly = true)
    public PageResponse<ShopDtos.RedemptionResponse> listRedemptionsPaged(String keyword, int page, int size) {
        List<ShopDtos.RedemptionResponse> filtered = listAll().stream()
                .filter(item -> PageResponse.matches(keyword, item.productName(), item.customerName(),
                        item.orderNo(), item.pickupCode()))
                .toList();
        return PageResponse.of(filtered, page, size);
    }

    /**
     * 验证商城。
     *
     * @param operatorId operatorID
     * @param id ID
     * @param ip IP地址
     * @return 兑换响应
     */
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

    /**
     * 取消商城。
     *
     * @param operatorId operatorID
     * @param id ID
     * @param ownerOnly 布尔值
     * @param ip IP地址
     * @return 兑换响应
     */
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

    /**
     * 查询图片路径。
     *
     * @param fileName 文件名称
     * @return 字符串结果
     */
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
        product.setCategoryId(resolveCategory(request.categoryId()).getId());
        List<ShopDtos.VariantRequest> variantRequests = request.variants() == null ? List.of() : request.variants();
        if (!variantRequests.isEmpty()) {
            // 有规格时：商品价取规格最低价、库存取规格库存合计，详情以下单所选规格为准
            product.setPrice(variantRequests.stream().map(ShopDtos.VariantRequest::price)
                    .min(java.math.BigDecimal::compareTo).orElse(request.price()));
            product.setStock(variantRequests.stream().mapToInt(ShopDtos.VariantRequest::stock).sum());
        } else {
            product.setPrice(request.price());
            product.setStock(request.stock());
        }
        product.setSortOrder(request.sortOrder());
        product.setStatus(request.status() == null ? "ACTIVE" : request.status());
    }

    private void replaceVariants(ShopProduct product, List<ShopDtos.VariantRequest> requests, long operatorId) {
        if (requests.size() > MAX_VARIANTS) {
            throw invalid("PRODUCT_VARIANT_INVALID", "商品规格最多 20 个");
        }
        List<ShopProductVariant> existing = variants.findAllByProductIdAndDeletedFalseOrderBySortOrderAscIdAsc(product.getId());
        Map<Long, ShopProductVariant> byId = new HashMap<>();
        for (ShopProductVariant item : existing) byId.put(item.getId(), item);
        java.util.Set<Long> kept = new java.util.HashSet<>();
        int order = 0;
        for (ShopDtos.VariantRequest request : requests) {
            ShopProductVariant variant = request.id() == null ? null : byId.get(request.id());
            if (variant == null) {
                variant = new ShopProductVariant();
                variant.setProductId(product.getId());
                variant.setCreatedBy(operatorId);
            } else {
                kept.add(variant.getId());
            }
            variant.setName(request.name().trim());
            variant.setPrice(request.price());
            variant.setStock(request.stock());
            variant.setSortOrder(request.sortOrder() == null ? order : request.sortOrder());
            variant.setStatus(request.status() == null ? "ACTIVE" : request.status());
            variant.setImagePath(StringUtils.hasText(request.imagePath()) ? request.imagePath().trim() : null);
            variant.setUpdatedBy(operatorId);
            variants.save(variant);
            order++;
        }
        for (ShopProductVariant item : existing) {
            if (!kept.contains(item.getId())) {
                item.setDeleted(true);
                item.setDeletedAt(Instant.now());
                item.setStatus("DISABLED");
                item.setUpdatedBy(operatorId);
                variants.save(item);
            }
        }
        variants.flush();
    }

    private List<String> normalizeDetailImages(ShopDtos.ProductRequest request, boolean creating) {
        if (request.detailImagePaths() == null) {
            return creating ? List.of() : null;
        }
        if (request.detailImagePaths().size() > MAX_DETAIL_IMAGES) {
            throw invalid("PRODUCT_IMAGE_INVALID", "详情图片最多 12 张");
        }
        List<String> paths = new ArrayList<>();
        for (String raw : request.detailImagePaths()) {
            String path = blankToNull(raw);
            if (path == null) continue;
            if (!IMAGE_PATH.matcher(path).matches()) {
                throw invalid("PRODUCT_IMAGE_INVALID", "商品图片需要先上传后再保存");
            }
            if (!paths.contains(path)) paths.add(path);
        }
        return paths;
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

    private void requireMainImage(ShopProduct product, List<String> mainPaths) {
        if (mainPaths != null) {
            if (mainPaths.isEmpty()) throw invalid("PRODUCT_IMAGE_REQUIRED", "商品必须上传至少一张主图");
            return;
        }
        if (StringUtils.hasText(product.getImagePath())) return;
        boolean hasMain = product.getId() != null && images.findAllByProductIdOrderBySortOrderAscIdAsc(product.getId()).stream()
                .anyMatch(image -> !"DETAIL".equals(image.getImageType()));
        if (!hasMain) throw invalid("PRODUCT_IMAGE_REQUIRED", "商品必须上传至少一张主图");
    }

    private void replaceImages(ShopProduct product, List<String> mainPaths, List<String> detailPaths) {
        List<ShopProductImage> existing = images.findAllByProductIdOrderBySortOrderAscIdAsc(product.getId());
        List<String> finalMain = mainPaths != null ? mainPaths : existing.stream()
                .filter(image -> !"DETAIL".equals(image.getImageType())).map(ShopProductImage::getImagePath).toList();
        List<String> finalDetail = detailPaths != null ? detailPaths : existing.stream()
                .filter(image -> "DETAIL".equals(image.getImageType())).map(ShopProductImage::getImagePath).toList();
        images.deleteByProductId(product.getId());
        images.flush();
        int order = 0;
        for (String path : finalMain) {
            ShopProductImage image = new ShopProductImage();
            image.setProductId(product.getId());
            image.setImagePath(path);
            image.setImageType("MAIN");
            image.setSortOrder(order++);
            images.save(image);
        }
        order = 0;
        for (String path : finalDetail) {
            ShopProductImage image = new ShopProductImage();
            image.setProductId(product.getId());
            image.setImagePath(path);
            image.setImageType("DETAIL");
            image.setSortOrder(order++);
            images.save(image);
        }
        images.flush();
    }

    private List<ShopDtos.ProductResponse> present(List<ShopProduct> items) {
        if (items.isEmpty()) return List.of();
        Map<Long, List<String>> galleries = new HashMap<>();
        Map<Long, List<String>> detailGalleries = new HashMap<>();
        Map<Long, List<ShopDtos.VariantResponse>> variantMap = new HashMap<>();
        List<Long> ids = items.stream().map(ShopProduct::getId).toList();
        for (ShopProductImage image : images.findAllByProductIdInOrderBySortOrderAscIdAsc(ids)) {
            Map<Long, List<String>> target = "DETAIL".equals(image.getImageType()) ? detailGalleries : galleries;
            target.computeIfAbsent(image.getProductId(), key -> new ArrayList<>()).add(image.getImagePath());
        }
        for (ShopProductVariant variant : variants.findAllByProductIdInAndDeletedFalseOrderBySortOrderAscIdAsc(ids)) {
            variantMap.computeIfAbsent(variant.getProductId(), key -> new ArrayList<>()).add(toVariantResponse(variant));
        }
        Map<Long, String> categoryNames = new HashMap<>();
        for (ShopCategory category : categories.findAllById(items.stream().map(ShopProduct::getCategoryId)
                .filter(java.util.Objects::nonNull).collect(Collectors.toSet()))) {
            categoryNames.put(category.getId(), category.getName());
        }
        return items.stream().map(item -> toResponse(item,
                galleries.getOrDefault(item.getId(), List.of()),
                detailGalleries.getOrDefault(item.getId(), List.of()),
                categoryNames.get(item.getCategoryId()),
                variantMap.getOrDefault(item.getId(), List.of()))).toList();
    }

    private ShopDtos.ProductResponse product(ShopProduct product) {
        List<ShopProductImage> all = images.findAllByProductIdOrderBySortOrderAscIdAsc(product.getId());
        List<String> gallery = all.stream().filter(image -> !"DETAIL".equals(image.getImageType()))
                .map(ShopProductImage::getImagePath).toList();
        List<String> detailGallery = all.stream().filter(image -> "DETAIL".equals(image.getImageType()))
                .map(ShopProductImage::getImagePath).toList();
        String categoryName = product.getCategoryId() == null ? null
                : categories.findById(product.getCategoryId()).map(ShopCategory::getName).orElse(null);
        List<ShopDtos.VariantResponse> variantResponses = variants
                .findAllByProductIdAndDeletedFalseOrderBySortOrderAscIdAsc(product.getId()).stream()
                .map(this::toVariantResponse).toList();
        return toResponse(product, gallery, detailGallery, categoryName, variantResponses);
    }

    private ShopDtos.VariantResponse toVariantResponse(ShopProductVariant variant) {
        return new ShopDtos.VariantResponse(variant.getId(), variant.getName(), variant.getPrice(),
                variant.getStock(), variant.getSortOrder(), variant.getStatus(), variant.getImagePath());
    }

    private ShopDtos.ProductResponse toResponse(ShopProduct product, List<String> gallery, List<String> detailGallery,
                                                String categoryName, List<ShopDtos.VariantResponse> variantResponses) {
        List<String> paths = gallery == null || gallery.isEmpty()
                ? (product.getImagePath() == null ? List.of() : List.of(product.getImagePath()))
                : gallery;
        List<ShopDtos.VariantResponse> safeVariants = variantResponses == null ? List.of() : variantResponses;
        java.math.BigDecimal displayPrice = product.getPrice();
        int displayStock = product.getStock();
        if (!safeVariants.isEmpty()) {
            // 有规格时列表价取在售规格最低价、库存取在售规格合计，与扣库存后的规格库存保持一致
            List<ShopDtos.VariantResponse> active = safeVariants.stream()
                    .filter(variant -> "ACTIVE".equals(variant.status())).toList();
            List<ShopDtos.VariantResponse> basis = active.isEmpty() ? safeVariants : active;
            displayPrice = basis.stream().map(ShopDtos.VariantResponse::price)
                    .min(java.math.BigDecimal::compareTo).orElse(displayPrice);
            displayStock = basis.stream().mapToInt(ShopDtos.VariantResponse::stock).sum();
        }
        return new ShopDtos.ProductResponse(
                product.getId(), product.getName(), product.getSubtitle(), product.getSummary(),
                product.getDescription(), product.getSpecification(), product.getUsageNote(),
                paths.isEmpty() ? null : paths.get(0), paths,
                detailGallery == null ? List.of() : detailGallery,
                product.getCategoryId(), categoryName,
                safeVariants,
                displayPrice, displayStock, product.getStatus(), product.getSortOrder(),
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
