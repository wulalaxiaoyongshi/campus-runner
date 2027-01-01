package com.campus.runner.modules.ai.support;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.runner.modules.order.entity.CampusOrder;
import com.campus.runner.modules.order.entity.ComplaintEvidence;
import com.campus.runner.modules.order.entity.OrderComplaint;
import com.campus.runner.modules.order.entity.OrderProof;
import com.campus.runner.modules.order.entity.OrderStatusLog;
import com.campus.runner.modules.order.mapper.ComplaintEvidenceMapper;
import com.campus.runner.modules.order.mapper.OrderProofMapper;
import com.campus.runner.modules.order.mapper.OrderStatusLogMapper;
import com.campus.runner.modules.realtime.entity.RealtimeMessage;
import com.campus.runner.modules.realtime.entity.RunnerLocationTrack;
import com.campus.runner.modules.realtime.mapper.RealtimeMessageMapper;
import com.campus.runner.modules.realtime.mapper.RunnerLocationTrackMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class AiComplaintFactAssembler {

    private final OrderStatusLogMapper orderStatusLogMapper;
    private final ComplaintEvidenceMapper complaintEvidenceMapper;
    private final OrderProofMapper orderProofMapper;
    private final RealtimeMessageMapper realtimeMessageMapper;
    private final RunnerLocationTrackMapper runnerLocationTrackMapper;
    private final AiComplaintContentSafetyService contentSafetyService;

    public Map<String, Object> draftFacts(CampusOrder order, List<Long> evidenceFileIds) {
        Map<String, Object> facts = baseOrderFacts(order);
        facts.put("submittedEvidenceFileIds", evidenceFileIds == null ? List.of() : evidenceFileIds);
        return facts;
    }

    public Map<String, Object> adminFacts(OrderComplaint complaint, CampusOrder order) {
        Map<String, Object> facts = baseOrderFacts(order);
        facts.put("complaintId", complaint.getId());
        facts.put("complaintNo", complaint.getComplaintNo());
        facts.put("complaintType", complaint.getComplaintType());
        facts.put("complaintStatus", complaint.getComplaintStatus());
        facts.put("complaintContent", contentSafetyService.mask(complaint.getComplaintContent()));
        facts.put("complaintCreateTime", complaint.getCreateTime());

        List<Map<String, Object>> timeline = new ArrayList<>();
        List<OrderStatusLog> logs = orderStatusLogMapper.selectList(new LambdaQueryWrapper<OrderStatusLog>()
                .eq(OrderStatusLog::getOrderId, order.getId())
                .orderByDesc(OrderStatusLog::getId).last("LIMIT 100"));
        logs.stream().sorted((a, b) -> Long.compare(a.getId(), b.getId())).forEach(log -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("eventType", log.getEventType());
            item.put("fromStatus", log.getFromStatus());
            item.put("toStatus", log.getToStatus());
            item.put("description", contentSafetyService.mask(log.getOperationDesc()));
            item.put("reason", contentSafetyService.mask(log.getReason()));
            item.put("occurredAt", log.getCreateTime());
            timeline.add(item);
        });
        facts.put("orderStatusTimeline", timeline);

        facts.put("complaintEvidence", complaintEvidenceMapper.selectList(
                new LambdaQueryWrapper<ComplaintEvidence>()
                        .eq(ComplaintEvidence::getComplaintId, complaint.getId())
                        .orderByAsc(ComplaintEvidence::getId).last("LIMIT 20"))
                .stream().map(item -> Map.of(
                        "fileId", item.getFileId(),
                        "evidenceType", item.getEvidenceType(),
                        "remark", contentSafetyService.mask(item.getEvidenceRemark() == null ? "" : item.getEvidenceRemark()),
                        "createTime", item.getCreateTime())).toList());

        facts.put("orderProofs", orderProofMapper.selectList(new LambdaQueryWrapper<OrderProof>()
                        .eq(OrderProof::getOrderId, order.getId())
                        .orderByAsc(OrderProof::getId).last("LIMIT 20"))
                .stream().map(item -> Map.of(
                        "proofType", item.getProofType(),
                        "fileId", item.getFileId(),
                        "remark", contentSafetyService.mask(item.getProofRemark() == null ? "" : item.getProofRemark()),
                        "createTime", item.getCreateTime())).toList());

        facts.put("chatMessages", realtimeMessageMapper.selectList(new LambdaQueryWrapper<RealtimeMessage>()
                        .eq(RealtimeMessage::getOrderId, order.getId())
                        .orderByDesc(RealtimeMessage::getId).last("LIMIT 50"))
                .stream().sorted((a, b) -> Long.compare(a.getId(), b.getId()))
                .map(item -> Map.of(
                        "senderType", item.getSenderType(),
                        "messageType", item.getMessageType(),
                        "content", contentSafetyService.mask(item.getContent() == null ? "" : item.getContent()),
                        "createTime", item.getCreateTime())).toList());

        List<RunnerLocationTrack> tracks = runnerLocationTrackMapper.selectList(
                new LambdaQueryWrapper<RunnerLocationTrack>()
                        .eq(RunnerLocationTrack::getOrderId, order.getId())
                        .orderByDesc(RunnerLocationTrack::getId).last("LIMIT 100"));
        facts.put("locationTrackSummary", Map.of(
                "sampleCount", tracks.size(),
                "firstReportTime", tracks.isEmpty() ? "" : String.valueOf(tracks.get(tracks.size() - 1).getReportTime()),
                "lastReportTime", tracks.isEmpty() ? "" : String.valueOf(tracks.get(0).getReportTime()),
                "abnormalCount", tracks.stream().filter(item -> Integer.valueOf(1).equals(item.getAbnormalFlag())).count()));
        return facts;
    }

    private Map<String, Object> baseOrderFacts(CampusOrder order) {
        Map<String, Object> facts = new LinkedHashMap<>();
        facts.put("orderId", order.getId());
        facts.put("orderNo", order.getOrderNo());
        facts.put("categoryName", order.getCategoryName());
        facts.put("orderStatus", order.getOrderStatus());
        facts.put("payStatus", order.getPayStatus());
        facts.put("fundStatus", order.getFundStatus());
        facts.put("pickupLocationName", contentSafetyService.mask(order.getPickupLocationName()));
        facts.put("deliveryLocationName", contentSafetyService.mask(order.getDeliveryLocationName()));
        facts.put("itemDescription", contentSafetyService.mask(order.getItemDescription()));
        facts.put("orderAmount", order.getOrderAmount());
        facts.put("expectDeliveryTime", order.getExpectDeliveryTime());
        facts.put("acceptTime", order.getAcceptTime());
        facts.put("pickupTime", order.getPickupTime());
        facts.put("deliveredTime", order.getDeliveredTime());
        facts.put("completeTime", order.getCompleteTime());
        facts.put("cancelTime", order.getCancelTime());
        facts.put("createTime", order.getCreateTime());
        return facts;
    }
}
