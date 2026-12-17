package com.pawcare.repository;

import com.pawcare.model.KennelType;
import com.pawcare.model.Stay;
import com.pawcare.model.StayStatus;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StayRepository extends JpaRepository<Stay, Long> {

  long countByKennelTypeAndCheckInDateAndStatus(
      KennelType kennelType, LocalDate checkInDate, StayStatus status);

  @Query(
      "SELECT s FROM Stay s "
          + "WHERE (:petName IS NULL OR LOWER(s.petName) LIKE LOWER(CONCAT('%', :petName, '%'))) "
          + "AND (:status IS NULL OR s.status = :status) "
          + "ORDER BY s.id ASC")
  List<Stay> search(
      @Param("petName") String petName, @Param("status") StayStatus status);

  @Query(
      "SELECT COUNT(s), COALESCE(SUM(s.totalPrice), 0), COALESCE(SUM(s.totalFee), 0), "
          + "COALESCE(SUM(s.discount), 0), COALESCE(SUM(s.finalAmount), 0) "
          + "FROM Stay s WHERE s.status = com.pawcare.model.StayStatus.COMPLETED "
          + "AND s.checkInDate = :date")
  Object[] revenueSummary(@Param("date") LocalDate date);
}
