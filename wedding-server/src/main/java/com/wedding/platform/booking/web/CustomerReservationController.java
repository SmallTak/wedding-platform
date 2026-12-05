package com.wedding.platform.booking.web;
import com.wedding.platform.booking.application.ReservationService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
/** 客户预约接口控制器，提供客户预约相关的 HTTP 接口。 */
@RestController @RequestMapping("/api/customer/reservations") @PreAuthorize("hasRole('CUSTOMER')")
public class CustomerReservationController {
    private final ReservationService service;
    /**
     * 构造客户预约控制器。
     *
     * @param service 预约服务
     */
    public CustomerReservationController(ReservationService service) {this.service=service;}
    /**
     * 创建客户预约。
     *
     * @param jwt 登录用户 JWT
     * @param body 请求体
     * @return 订单
     */
    @PostMapping public ReservationDtos.Order create(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody ReservationDtos.Create body) {return service.create(id(jwt),body);}
    /**
     * 分页查询客户预约列表。
     *
     * @param jwt 登录用户 JWT
     * @param page 页码（从 0 开始）
     * @param size 每页条数
     * @param status 状态
     * @return 订单分页结果
     */
    @GetMapping public ReservationDtos.OrderPage list(@AuthenticationPrincipal Jwt jwt,@RequestParam(defaultValue="0") int page,
        @RequestParam(defaultValue="20") int size,@RequestParam(required=false) String status) {return service.list(id(jwt),false,page,size,status);}
    /**
     * 查询客户预约提交记录。
     *
     * @param jwt 登录用户 JWT
     * @param requestId 请求ID
     * @return 订单
     */
    @GetMapping("/submissions/{requestId}") public ReservationDtos.Order submission(@AuthenticationPrincipal Jwt jwt,@PathVariable String requestId) {return service.submission(id(jwt),requestId);}
    /**
     * 查询客户预约详情。
     *
     * @param jwt 登录用户 JWT
     * @param no 编号
     * @return 订单
     */
    @GetMapping("/{no}") public ReservationDtos.Order detail(@AuthenticationPrincipal Jwt jwt,@PathVariable String no) {return service.detail(id(jwt),false,no);}
    /**
     * 发起客户预约支付。
     *
     * @param jwt 登录用户 JWT
     * @param no 编号
     * @return 键值映射结果
     */
    @PostMapping("/{no}/payment") public Map<String,String> payment(@AuthenticationPrincipal Jwt jwt,@PathVariable String no) {return service.payment(id(jwt),no);}
    /**
     * 同步客户预约。
     *
     * @param jwt 登录用户 JWT
     * @param no 编号
     * @return 订单
     */
    @PostMapping("/{no}/sync") public ReservationDtos.Order sync(@AuthenticationPrincipal Jwt jwt,@PathVariable String no) {return service.sync(id(jwt),false,no);}
    /**
     * 取消客户预约。
     *
     * @param jwt 登录用户 JWT
     * @param no 编号
     * @return 订单
     */
    @PostMapping("/{no}/cancel") public ReservationDtos.Order cancel(@AuthenticationPrincipal Jwt jwt,@PathVariable String no) {return service.cancel(id(jwt),no);}
    /**
     * 申请客户预约退款。
     *
     * @param jwt 登录用户 JWT
     * @param no 编号
     * @param body 请求体
     * @return 订单
     */
    @PostMapping("/{no}/refund") public ReservationDtos.Order refund(@AuthenticationPrincipal Jwt jwt,@PathVariable String no,@Valid @RequestBody ReservationDtos.Reason body) {return service.requestRefund(id(jwt),no,body.reason());}
    private Long id(Jwt jwt) {return Long.valueOf(jwt.getClaimAsString("uid"));}
}
