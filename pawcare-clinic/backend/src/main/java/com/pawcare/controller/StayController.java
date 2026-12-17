package com.pawcare.controller;

import com.pawcare.dto.CompleteStayRequest;
import com.pawcare.dto.CreateStayRequest;
import com.pawcare.dto.DailyReportResponse;
import com.pawcare.dto.RescheduleRequest;
import com.pawcare.dto.RescheduleResponse;
import com.pawcare.model.RescheduleLog;
import com.pawcare.model.Stay;
import com.pawcare.service.StayService;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class StayController {

  private final StayService stayService;

  public StayController(StayService stayService) {
    this.stayService = stayService;
  }

  @GetMapping("/stays")
  public List<Stay> listStays(
      @RequestParam(required = false) String petName,
      @RequestParam(required = false) String status) {
    return stayService.listStays(petName, status);
  }

  @PostMapping("/stays")
  public ResponseEntity<Stay> createStay(@RequestBody CreateStayRequest request) {
    Stay stay = stayService.createStay(request);
    return ResponseEntity.status(HttpStatus.CREATED).body(stay);
  }

  @PostMapping("/stays/{id}/cancel")
  public Stay cancelStay(@PathVariable Long id) {
    return stayService.cancelStay(id);
  }

  @PostMapping("/stays/{id}/reschedule")
  public RescheduleResponse rescheduleStay(
      @PathVariable Long id, @RequestBody RescheduleRequest request) {
    String newDate = request == null ? null : request.newCheckInDate();
    return stayService.rescheduleStay(id, newDate);
  }

  @GetMapping("/stays/{id}/history")
  public List<RescheduleLog> getHistory(@PathVariable Long id) {
    return stayService.getHistory(id);
  }

  @PostMapping("/stays/{id}/complete")
  public Stay completeStay(
      @PathVariable Long id, @RequestBody(required = false) CompleteStayRequest request) {
    return stayService.completeStay(id, request);
  }

  @GetMapping("/reports/daily")
  public DailyReportResponse dailyReport(@RequestParam(required = false) String date) {
    return stayService.dailyReport(date);
  }
}
