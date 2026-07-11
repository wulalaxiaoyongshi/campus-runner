package com.campus.runner.modules.eta.engine;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * ETA 距离计算器。
 *
 * 第一版使用 Haversine 公式计算直线距离。
 *
 * 企业级说明：
 * 1. 校园场景内，直线距离可作为第一版近似。
 * 2. 后续可替换成高德/腾讯地图路线距离。
 * 3. 单独抽出来，方便以后替换，不影响 Service。
 */
@Component
public class EtaDistanceCalculator {

    /**
     * 地球平均半径，单位米。
     */
    private static final double EARTH_RADIUS_METERS = 6371000D;

    /**
     * 计算两点距离，单位米。
     */
    public Integer distanceMeters(
            BigDecimal longitude1,
            BigDecimal latitude1,
            BigDecimal longitude2,
            BigDecimal latitude2) {

        validateCoordinate(
                longitude1,
                latitude1
        );

        validateCoordinate(
                longitude2,
                latitude2
        );

        try {
            double lat1 =
                    Math.toRadians(
                            latitude1.doubleValue()
                    );

            double lat2 =
                    Math.toRadians(
                            latitude2.doubleValue()
                    );

            double deltaLat =
                    Math.toRadians(
                            latitude2.subtract(latitude1)
                                    .doubleValue()
                    );

            double deltaLng =
                    Math.toRadians(
                            longitude2.subtract(longitude1)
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

        } catch (Exception exception) {
            throw new BusinessException(
                    ErrorCodeEnum.ETA_DISTANCE_CALCULATION_FAILED,
                    "ETA距离计算失败"
            );
        }
    }

    /**
     * 判断坐标是否完整。
     */
    public boolean hasCoordinate(
            BigDecimal longitude,
            BigDecimal latitude) {

        return longitude != null
                && latitude != null;
    }

    private void validateCoordinate(
            BigDecimal longitude,
            BigDecimal latitude) {

        if (longitude == null || latitude == null) {
            throw new BusinessException(
                    ErrorCodeEnum.ETA_LOCATION_COORDINATE_MISSING,
                    "地点经纬度未配置"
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