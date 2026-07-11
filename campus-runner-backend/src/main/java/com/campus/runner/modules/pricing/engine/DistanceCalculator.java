package com.campus.runner.modules.pricing.engine;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.location.entity.CampusLocationDict;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * 距离计算器。
 *
 * 第一版使用 Haversine 公式计算两点直线距离。
 *
 * Haversine 是什么：
 * 根据经纬度计算地球表面两点之间的近似距离。
 *
 * 企业级说明：
 * 1. 第一版做校园内计价，直线距离基本够用。
 * 2. 后续如果接入地图服务，可以替换为骑行/步行路线距离。
 * 3. 这个类单独抽出来，就是为了以后替换算法方便。
 */
@Component
public class DistanceCalculator {

    /**
     * 地球平均半径，单位米。
     */
    private static final double EARTH_RADIUS_METERS = 6371000.0D;

    /**
     * 计算两个地点之间的距离。
     *
     * @param pickupLocation   取件地点，可以为空
     * @param deliveryLocation 送达地点，不能为空
     * @return 距离，单位米
     */
    public Integer calculateDistanceMeters(
            CampusLocationDict pickupLocation,
            CampusLocationDict deliveryLocation) {

        /*
         * 取件地点为空时，第一版按 0 米处理。
         * 例如：
         * 用户只选择送达地点，或者某些代办类任务没有固定取件点。
         */
        if (pickupLocation == null) {
            return 0;
        }

        if (deliveryLocation == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PRICING_CALCULATION_FAILED,
                    "送达地点不能为空"
            );
        }

        validateLocationCoordinate(
                pickupLocation,
                "取件地点未配置经纬度"
        );

        validateLocationCoordinate(
                deliveryLocation,
                "送达地点未配置经纬度"
        );

        double lat1 =
                Math.toRadians(
                        pickupLocation.getLatitude()
                                .doubleValue()
                );

        double lat2 =
                Math.toRadians(
                        deliveryLocation.getLatitude()
                                .doubleValue()
                );

        double deltaLat =
                Math.toRadians(
                        deliveryLocation.getLatitude()
                                .subtract(
                                        pickupLocation.getLatitude()
                                )
                                .doubleValue()
                );

        double deltaLng =
                Math.toRadians(
                        deliveryLocation.getLongitude()
                                .subtract(
                                        pickupLocation.getLongitude()
                                )
                                .doubleValue()
                );

        double a =
                Math.sin(deltaLat / 2)
                        * Math.sin(deltaLat / 2)
                        + Math.cos(lat1)
                        * Math.cos(lat2)
                        * Math.sin(deltaLng / 2)
                        * Math.sin(deltaLng / 2);

        double c =
                2 * Math.atan2(
                        Math.sqrt(a),
                        Math.sqrt(1 - a)
                );

        double distance =
                EARTH_RADIUS_METERS * c;

        return Math.max(
                0,
                (int) Math.round(distance)
        );
    }

    private void validateLocationCoordinate(
            CampusLocationDict location,
            String message) {

        BigDecimal longitude =
                location.getLongitude();

        BigDecimal latitude =
                location.getLatitude();

        if (longitude == null || latitude == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PRICING_CALCULATION_FAILED,
                    message
            );
        }

        if (longitude.compareTo(
                new BigDecimal("-180")) < 0
                || longitude.compareTo(
                new BigDecimal("180")) > 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PRICING_CALCULATION_FAILED,
                    "地点经度不合法"
            );
        }

        if (latitude.compareTo(
                new BigDecimal("-90")) < 0
                || latitude.compareTo(
                new BigDecimal("90")) > 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PRICING_CALCULATION_FAILED,
                    "地点纬度不合法"
            );
        }
    }
}