package com.campus.runner.modules.ai.operations.persistence;

import com.campus.runner.modules.ai.entity.AiOpsQueryFeedback;
import com.campus.runner.modules.ai.mapper.AiOpsQueryFeedbackMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class OpsAiFeedbackPersistenceService {

    private final AiOpsQueryFeedbackMapper feedbackMapper;

    @Transactional(
            propagation = Propagation.REQUIRES_NEW,
            rollbackFor = Exception.class
    )
    public void upsert(
            Long queryId,
            Long adminId,
            String feedbackType,
            String comment) {
        AiOpsQueryFeedback feedback =
                feedbackMapper.selectByQueryAndAdminForUpdate(
                        queryId,
                        adminId
                );
        if (feedback != null) {
            feedback.setFeedbackType(feedbackType);
            feedback.setComment(comment);
            feedbackMapper.updateById(feedback);
            return;
        }

        AiOpsQueryFeedback created = new AiOpsQueryFeedback();
        created.setQueryId(queryId);
        created.setAdminId(adminId);
        created.setFeedbackType(feedbackType);
        created.setComment(comment);
        try {
            feedbackMapper.insert(created);
        } catch (DuplicateKeyException duplicate) {
            AiOpsQueryFeedback concurrent =
                    feedbackMapper.selectByQueryAndAdminForUpdate(
                            queryId,
                            adminId
                    );
            if (concurrent == null) {
                throw duplicate;
            }
            concurrent.setFeedbackType(feedbackType);
            concurrent.setComment(comment);
            feedbackMapper.updateById(concurrent);
        }
    }
}
