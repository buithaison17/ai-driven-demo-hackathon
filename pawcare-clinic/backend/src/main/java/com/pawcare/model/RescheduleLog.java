package com.pawcare.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "reschedule_logs")
public class RescheduleLog {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "stay_id", nullable = false)
  private Long stayId;

  @Column(name = "old_check_in_date", nullable = false)
  private LocalDate oldCheckInDate;

  @Column(name = "new_check_in_date", nullable = false)
  private LocalDate newCheckInDate;

  @Column(name = "days_before", nullable = false)
  private Integer daysBefore;

  @Column(nullable = false)
  private Integer fee;

  @Column(name = "performed_at", nullable = false)
  private LocalDateTime performedAt;

  public Long getId() {
    return id;
  }

  public void setId(Long id) {
    this.id = id;
  }

  public Long getStayId() {
    return stayId;
  }

  public void setStayId(Long stayId) {
    this.stayId = stayId;
  }

  public LocalDate getOldCheckInDate() {
    return oldCheckInDate;
  }

  public void setOldCheckInDate(LocalDate oldCheckInDate) {
    this.oldCheckInDate = oldCheckInDate;
  }

  public LocalDate getNewCheckInDate() {
    return newCheckInDate;
  }

  public void setNewCheckInDate(LocalDate newCheckInDate) {
    this.newCheckInDate = newCheckInDate;
  }

  public Integer getDaysBefore() {
    return daysBefore;
  }

  public void setDaysBefore(Integer daysBefore) {
    this.daysBefore = daysBefore;
  }

  public Integer getFee() {
    return fee;
  }

  public void setFee(Integer fee) {
    this.fee = fee;
  }

  public LocalDateTime getPerformedAt() {
    return performedAt;
  }

  public void setPerformedAt(LocalDateTime performedAt) {
    this.performedAt = performedAt;
  }
}
