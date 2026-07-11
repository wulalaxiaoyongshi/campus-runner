package com.campus.runner.modules.dispatch.vo;

import lombok.Data;

import java.util.List;

/**
 * 派单任务详情 VO。
 */
@Data
public class DispatchTaskDetailVO {

    private DispatchTaskVO task;

    private List<DispatchTaskCandidateVO> candidates;
}