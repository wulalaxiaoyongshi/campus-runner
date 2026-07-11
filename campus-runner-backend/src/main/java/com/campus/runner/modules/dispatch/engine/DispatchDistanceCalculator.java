package com.campus.runner.modules.dispatch.engine;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 派单距离计算器。
 *
 * 第一版使用 Haversine 公式计算直线距离。
 *
 * 后续如果接入地图路径规划，可以替换成：
 * 1. 高德地图骑行距离
 * 2. 腾讯地图步行距离
 * 3. 校园内部道路图
 */
@Component
public class DispatchDistanceCalculator {

    private static final double EARTH_RADIUS_METERS = 6371000D;

    /**
     * 计算两点直线距离，单位米。
     *
     * 参数顺序：
     * longitude 经度
     * latitude 纬度
     */
    public BigDecimal distanceMeters(
            BigDecimal fromLongitude,
            BigDecimal fromLatitude,
            BigDecimal toLongitude,
            BigDecimal toLatitude) {

        validateCoordinate(
                fromLongitude,
                fromLatitude
        );

        validateCoordinate(
                toLongitude,
                toLatitude
        );

        try {
            double lat1 =
                    Math.toRadians(
                            fromLatitude.doubleValue()
                    );

            double lat2 =
                    Math.toRadians(
                            toLatitude.doubleValue()
                    );

            double deltaLat =
                    Math.toRadians(
                            toLatitude
                                    .subtract(fromLatitude)
                                    .doubleValue()
                    );

            double deltaLon =
                    Math.toRadians(
                            toLongitude
                                    .subtract(fromLongitude)
                                    .doubleValue()
                    );

            double a =
                    Math.sin(deltaLat / 2)
                            * Math.sin(deltaLat / 2)
                            + Math.cos(lat1)
                            * Math.cos(lat2)
                            * Math.sin(deltaLon / 2)
                            * Math.sin(deltaLon / 2);

            double c =
                    2 * Math.atan2(
                            Math.sqrt(a),
                            Math.sqrt(1 - a)
                    );

            return BigDecimal.valueOf(
                    EARTH_RADIUS_METERS * c
            ).setScale(
                    2,
                    RoundingMode.HALF_UP
            );

        } catch (Exception exception) {
            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_CANDIDATE_CALC_FAILED,
                    "派单距离计算失败"
            );
        }
    }

    private void validateCoordinate(
            BigDecimal longitude,
            BigDecimal latitude) {

        if (longitude == null || latitude == null) {
            throw new BusinessException(
                    ErrorCodeEnum.ETA_LOCATION_COORDINATE_MISSING,
                    "经纬度不能为空"
            );
        }

        if (longitude.compareTo(
                BigDecimal.valueOf(-180)) < 0
                || longitude.compareTo(
                BigDecimal.valueOf(180)) > 0) {

            throw new BusinessException(
                    ErrorCodeEnum.ETA_LOCATION_COORDINATE_INVALID,
                    "经度不合法"
            );
        }

        if (latitude.compareTo(
                BigDecimal.valueOf(-90)) < 0
                || latitude.compareTo(
                BigDecimal.valueOf(90)) > 0) {

            throw new BusinessException(
                    ErrorCodeEnum.ETA_LOCATION_COORDINATE_INVALID,
                    "纬度不合法"
            );
        }
    }
}