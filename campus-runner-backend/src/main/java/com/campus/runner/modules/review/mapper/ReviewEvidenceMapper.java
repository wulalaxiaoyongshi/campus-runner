package com.campus.runner.modules.review.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.review.entity.ReviewEvidence;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 评价证据 Mapper。
 */
@Mapper
public interface ReviewEvidenceMapper extends BaseMapper<ReviewEvidence> {

    /**
     * 根据评价 ID 查询证据列表。
     */
    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            review_id,
            file_id,
            uploader_id,
            evidence_type,
            sort_no,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM review_evidence
        WHERE review_id = #{reviewId}
          AND deleted = 0
        ORDER BY sort_no ASC, id ASC
        """)
    List<ReviewEvidence> selectByReviewId(
            @Param("reviewId") Long reviewId
    );
}