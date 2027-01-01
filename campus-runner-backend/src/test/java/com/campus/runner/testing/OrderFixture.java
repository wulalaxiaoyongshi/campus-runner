package com.campus.runner.testing;

import cn.dev33.satoken.context.mock.SaTokenContextMockUtil;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.modules.order.dto.MockPayOrderDTO;
import com.campus.runner.modules.order.dto.OrderCreateDTO;
import com.campus.runner.modules.order.service.AppOrderService;
import com.campus.runner.modules.order.vo.MockPayVO;
import com.campus.runner.modules.order.vo.OrderCreateVO;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import static org.junit.jupiter.api.Assertions.*;

record OrderFixture(long user, long category, long pickup, long delivery, long quote, String request, String token) {
    static OrderFixture prepare(JdbcTemplate db, TransactionTemplate tx, String request) {
        return tx.execute(status -> {
            assertEquals(1, db.queryForObject("""
                SELECT COUNT(*) FROM order_timeout_rule WHERE rule_code='WAIT_PAY_AUTO_CLOSE'
                AND deleted=0 AND rule_status=1 AND timeout_action=1 AND trigger_order_status=0
                AND trigger_pay_status=0 AND trigger_fund_status=0
                """, Integer.class));
            long user = insert(db,"INSERT INTO sys_user(openid) VALUES (?)", "it-"+UUID.randomUUID());
            long category = insert(db,"INSERT INTO category(category_code,category_name) VALUES (?,'Test delivery')", UUID.randomUUID().toString());
            long pickup = location(db), delivery = location(db);
            long quote = quote(db,user,category,pickup,delivery);
            String token = SaTokenContextMockUtil.setMockContext(() -> {
                StpKit.APP.login(user);
                return StpKit.APP.getTokenValue();
            });
            return new OrderFixture(user,category,pickup,delivery,quote,request,token);
        });
    }
    static long quote(JdbcTemplate db,long user,long category,long pickup,long delivery) {
        return insert(db,"""
                INSERT INTO price_quote(quote_no,request_id,user_id,category_id,pickup_location_id,delivery_location_id,
                base_amount,total_amount,rule_version,expires_at) VALUES (?,?,?,?,?,?,10,10,'it-v1',NOW()+INTERVAL 1 HOUR)
                """,UUID.randomUUID().toString(),UUID.randomUUID().toString(),user,category,pickup,delivery);
    }
    private static long location(JdbcTemplate db) {
        return insert(db,"INSERT INTO campus_location_dict(location_code,location_name,location_type) VALUES (?,'Fixture location',1)",UUID.randomUUID().toString());
    }
    // Called inside a fixture transaction, so LAST_INSERT_ID belongs to the insert connection.
    static long insert(JdbcTemplate db,String sql,Object... params) {
        assertEquals(1,db.update(sql,params));
        return db.queryForObject("SELECT LAST_INSERT_ID()",Long.class);
    }
    String key() { return "APP_ORDER:CREATE:"+user+":"+request; }
    OrderCreateVO pendingOrder(AppOrderService orders) {
        return authenticated(() -> orders.createOrder(dto()));
    }
    MockPayVO pay(AppOrderService orders, long orderId) {
        var payment = new MockPayOrderDTO();
        payment.setRequestId(UUID.randomUUID().toString());
        return authenticated(() -> orders.mockPay(orderId, payment));
    }
    OrderCreateDTO dto() {
        var dto = new OrderCreateDTO();
        dto.setRequestId(request);
        dto.setCategoryId(category);
        dto.setPriceQuoteId(quote);
        dto.setPickupLocationId(pickup);
        dto.setDeliveryLocationId(delivery);
        dto.setDeliveryAddressDetail("Test building");
        dto.setPickupAddressDetail("Pickup building");
        dto.setContactName("Fixture");
        dto.setContactPhone("13800000000");
        dto.setItemDescription("Test parcel");
        return dto;
    }
    <T> T authenticated(Supplier<T> call) {
        return authenticated(user,token,call);
    }
    static <T> T authenticated(long user,String token,Supplier<T> call) {
        return SaTokenContextMockUtil.setMockContext(() -> {
            StpKit.APP.setTokenValueToStorage(token);
            assertEquals(user,StpKit.APP.getLoginIdAsLong());
            return call.get();
        });
    }
}
