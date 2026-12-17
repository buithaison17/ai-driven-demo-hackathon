package com.pawcare.dto;

import java.util.List;

public record DailyReportResponse(
    String date,
    List<CapacityInfo> capacity,
    int completedCount,
    int totalRevenue,
    int totalRescheduleFee,
    int totalDiscount,
    int totalFinalAmount) {}
