package com.campus.runner.modules.eta.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.eta.entity.EtaPrediction;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * ETA 预测记录 Mapper。
 */
@Mapper
public interface EtaPredictionMapper extends BaseMapper<EtaPrediction> {

    /**
     * 查询订单最新 ETA 预测记录。
     */
    @Select("""
        SELECT
            id,
            prediction_no,
            request_id,
            school_id,
            campus_id,
            user_id,
            runner_id,
            order_id,
            order_no,
            category_id,
            pickup_location_id,
            delivery_location_id,
            pickup_address_detail,
            delivery_address_detail,
            item_weight_kg,
            planned_start_time,
            order_status,
            trigger_type,
            distance_meters,
            pickup_minutes,
            delivery_minutes,
            total_minutes,
            confidence_low_minutes,
            confidence_high_minutes,
            predicted_pickup_at,
            predicted_delivery_at,
            actual_delivery_at,
            absolute_error_minutes,
            model_mode,
            model_version,
            factors_json,
            input_snapshot_json,
            version,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM eta_prediction
        WHERE order_id = #{orderId}
          AND deleted = 0
        ORDER BY create_time DESC, id DESC
        LIMIT 1
        """)
    EtaPrediction selectLatestByOrderId(
            @Param("orderId") Long orderId
    );

    /**
     * 根据预测编号查询。
     */
    @Select("""
        SELECT
            id,
            prediction_no,
            request_id,
            school_id,
            campus_id,
            user_id,
            runner_id,
            order_id,
            order_no,
            category_id,
            pickup_location_id,
            delivery_location_id,
            pickup_address_detail,
            delivery_address_detail,
            item_weight_kg,
            planned_start_time,
            order_status,
            trigger_type,
            distance_meters,
            pickup_minutes,
            delivery_minutes,
            total_minutes,
            confidence_low_minutes,
            confidence_high_minutes,
            predicted_pickup_at,
            predicted_delivery_at,
            actual_delivery_at,
            absolute_error_minutes,
            model_mode,
            model_version,
            factors_json,
            input_snapshot_json,
            version,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM eta_prediction
        WHERE prediction_no = #{predictionNo}
          AND deleted = 0
        LIMIT 1
        """)
    EtaPrediction selectByPredictionNo(
            @Param("predictionNo") String predictionNo
    );
}