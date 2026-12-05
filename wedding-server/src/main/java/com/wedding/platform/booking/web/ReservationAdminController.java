package com.wedding.platform.booking.web;
import com.wedding.platform.booking.application.ReservationService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
/** 预约管理端接口控制器，提供预约管理端相关的 HTTP 接口。 */
@RestController @RequestMapping("/api/admin") @PreAuthorize("hasRole('ADMIN') and hasAuthority('/operations/reservations')")
public class ReservationAdminController {
    private final ReservationService service;
    /**
     * 构造预约管理端控制器。
     *
     * @param service 预约服务
     */
    public ReservationAdminController(ReservationService service) {this.service=service;}
    /**
     * 获取预约管理端设置。
     *
     * @param jwt 登录用户 JWT
     * @return 设置
     */
    @GetMapping("/reservation-settings") public ReservationDtos.Settings settings(@AuthenticationPrincipal Jwt jwt) {return service.adminSettings(id(jwt));}
    /**
     * 获取预约管理端设置。
     *
     * @param jwt 登录用户 JWT
     * @param body 更新设置参数
     * @return 设置
     */
    @PutMapping("/reservation-settings") public ReservationDtos.Settings settings(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody ReservationDtos.UpdateSettings body) {return service.updateSettings(id(jwt),body);}
    /**
     * 分页查询预约管理端列表。
     *
     * @param jwt 登录用户 JWT
     * @param page 页码（从 0 开始）
     * @param size 每页条数
     * @param status 状态
     * @return 订单分页结果
     */
    @GetMapping("/reservations") public ReservationDtos.OrderPage list(@AuthenticationPrincipal Jwt jwt,@RequestParam(defaultValue="0") int page,
        @RequestParam(defaultValue="20") int size,@RequestParam(required=false) String status) {return service.list(id(jwt),true,page,size,status);}
    /**
     * 查询预约管理端详情。
     *
     * @param jwt 登录用户 JWT
     * @param no 编号
     * @return 订单
     */
    @GetMapping("/reservations/{no}") public ReservationDtos.Order detail(@AuthenticationPrincipal Jwt jwt,@PathVariable String no) {return service.detail(id(jwt),true,no);}
    /**
     * 同步预约管理端。
     *
     * @param jwt 登录用户 JWT
     * @param no 编号
     * @return 订单
     */
    @PostMapping("/reservations/{no}/sync") public ReservationDtos.Order sync(@AuthenticationPrincipal Jwt jwt,@PathVariable String no) {return service.sync(id(jwt),true,no);}
    /**
     * 审核预约管理端。
     *
     * @param jwt 登录用户 JWT
     * @param no 编号
     * @param body 请求体
     * @return 订单
     */
    @PostMapping("/reservations/{no}/refund-review") public ReservationDtos.Order review(@AuthenticationPrincipal Jwt jwt,@PathVariable String no,@Valid @RequestBody ReservationDtos.Review body) {return service.reviewRefund(id(jwt),no,body);}
    /**
     * 更新预约管理端进度。
     *
     * @param jwt 登录用户 JWT
     * @param no 编号
     * @param body 请求体
     * @return 订单
     */
    @PutMapping("/reservations/{no}/progress") public ReservationDtos.Order progress(@AuthenticationPrincipal Jwt jwt,@PathVariable String no,@Valid @RequestBody ReservationDtos.Progress body) {return service.progress(id(jwt),no,body);}
    private Long id(Jwt jwt) {return Long.valueOf(jwt.getClaimAsString("uid"));}
}
