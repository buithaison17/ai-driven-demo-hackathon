package com.pawcare.service;

import com.pawcare.dto.CapacityInfo;
import com.pawcare.dto.CompleteStayRequest;
import com.pawcare.dto.CreateStayRequest;
import com.pawcare.dto.DailyReportResponse;
import com.pawcare.dto.RescheduleResponse;
import com.pawcare.exception.ApiException;
import com.pawcare.model.KennelType;
import com.pawcare.model.RescheduleLog;
import com.pawcare.model.Stay;
import com.pawcare.model.StayStatus;
import com.pawcare.repository.RescheduleLogRepository;
import com.pawcare.repository.StayRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StayService {

  public static final int MAX_CAPACITY_PER_TYPE = 4;
  public static final int MAX_NIGHTS = 30;
  public static final int MAX_RESCHEDULES = 2;
  public static final String LOYALTY_CODE = "PAW10";
  public static final double LOYALTY_DISCOUNT_RATE = 0.10;
  public static final int LOYALTY_DISCOUNT_CAP = 100_000;
  public static final int LOYALTY_MIN_NIGHTS = 2;
  public static final double FEE_RATE_1_2_DAYS = 0.15;
  public static final double FEE_RATE_SAME_DAY = 0.30;

  private static final DateTimeFormatter STRICT_DATE =
      DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT);

  private final StayRepository stayRepository;
  private final RescheduleLogRepository rescheduleLogRepository;
  private final LocalDate today;

  public StayService(
      StayRepository stayRepository,
      RescheduleLogRepository rescheduleLogRepository,
      @Value("${pawcare.today:2026-12-20}") String configuredToday) {
    this.stayRepository = stayRepository;
    this.rescheduleLogRepository = rescheduleLogRepository;
    this.today = LocalDate.parse(configuredToday);
  }

  public LocalDate getToday() {
    return today;
  }

  @Transactional(readOnly = true)
  public List<Stay> listStays(String rawPetName, String rawStatus) {
    String petName = normalizePetName(rawPetName);
    StayStatus status = parseStatus(rawStatus);
    return stayRepository.search(petName, status);
  }

  @Transactional
  public Stay createStay(CreateStayRequest request) {
    if (request == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "Request body is required");
    }
    String petName = requireNonBlank(request.petName(), "petName");
    String ownerName = requireNonBlank(request.ownerName(), "ownerName");
    KennelType kennelType = parseKennelType(request.kennelType());
    LocalDate checkInDate = parseCheckInDate(request.checkInDate());
    Integer nights = request.nights();
    if (nights == null || nights < 1 || nights > MAX_NIGHTS) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST, "nights must be an integer between 1 and " + MAX_NIGHTS);
    }

    assertCapacityAvailable(kennelType, checkInDate);

    Stay stay = new Stay();
    stay.setPetName(petName);
    stay.setOwnerName(ownerName);
    stay.setKennelType(kennelType);
    stay.setCheckInDate(checkInDate);
    stay.setNights(nights);
    stay.setTotalPrice(kennelType.getPricePerNight() * nights);
    stay.setStatus(StayStatus.BOOKED);
    stay.setRescheduleCount(0);
    stay.setTotalFee(0);
    stay.setDiscount(0);
    stay.setFinalAmount(null);
    return stayRepository.save(stay);
  }

  @Transactional
  public Stay cancelStay(Long stayId) {
    Stay stay = findStayOrThrow(stayId);
    if (stay.getStatus() != StayStatus.BOOKED) {
      throw new ApiException(
          HttpStatus.CONFLICT, "Only BOOKED stays can be cancelled, current status: "
              + stay.getStatus());
    }
    stay.setStatus(StayStatus.CANCELLED);
    return stayRepository.save(stay);
  }

  @Transactional
  public RescheduleResponse rescheduleStay(Long stayId, String rawNewDate) {
    Stay stay = findStayOrThrow(stayId);
    if (stay.getStatus() != StayStatus.BOOKED) {
      throw new ApiException(
          HttpStatus.CONFLICT, "Only BOOKED stays can be rescheduled, current status: "
              + stay.getStatus());
    }
    if (stay.getRescheduleCount() >= MAX_RESCHEDULES) {
      throw new ApiException(
          HttpStatus.CONFLICT,
          "Maximum reschedule limit reached (" + MAX_RESCHEDULES + " times)");
    }

    LocalDate newDate = parseStrictDate(rawNewDate, "newCheckInDate");
    LocalDate oldDate = stay.getCheckInDate();
    if (newDate.equals(oldDate)) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST, "newCheckInDate must differ from the current check-in date");
    }
    if (newDate.isBefore(today)) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST, "newCheckInDate must not be before today (" + today + ")");
    }

    long daysBefore = ChronoUnit.DAYS.between(today, oldDate);
    if (daysBefore < 0) {
      throw new ApiException(
          HttpStatus.CONFLICT, "Stay check-in date has already passed; reschedule not allowed");
    }

    assertCapacityAvailable(stay.getKennelType(), newDate);

    int fee = computeRescheduleFee(stay.getTotalPrice(), daysBefore);

    stay.setCheckInDate(newDate);
    stay.setRescheduleCount(stay.getRescheduleCount() + 1);
    stay.setTotalFee(stay.getTotalFee() + fee);
    Stay saved = stayRepository.save(stay);

    RescheduleLog log = new RescheduleLog();
    log.setStayId(saved.getId());
    log.setOldCheckInDate(oldDate);
    log.setNewCheckInDate(newDate);
    log.setDaysBefore((int) daysBefore);
    log.setFee(fee);
    log.setPerformedAt(LocalDateTime.now());
    rescheduleLogRepository.save(log);

    List<RescheduleLog> history = rescheduleLogRepository.findByStayIdOrderByIdAsc(saved.getId());
    return new RescheduleResponse(saved, fee, history);
  }

  @Transactional(readOnly = true)
  public List<RescheduleLog> getHistory(Long stayId) {
    findStayOrThrow(stayId);
    return rescheduleLogRepository.findByStayIdOrderByIdAsc(stayId);
  }

  @Transactional
  public Stay completeStay(Long stayId, CompleteStayRequest request) {
    Stay stay = findStayOrThrow(stayId);
    if (stay.getStatus() != StayStatus.BOOKED) {
      throw new ApiException(
          HttpStatus.CONFLICT, "Only BOOKED stays can be completed, current status: "
              + stay.getStatus());
    }

    String loyaltyCode = request == null ? null : request.loyaltyCode();
    int discount = 0;
    if (loyaltyCode != null && !loyaltyCode.isBlank()) {
      String code = loyaltyCode.trim();
      if (!LOYALTY_CODE.equals(code)) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid loyaltyCode: " + code);
      }
      if (stay.getNights() < LOYALTY_MIN_NIGHTS) {
        throw new ApiException(
            HttpStatus.BAD_REQUEST,
            "Loyalty code PAW10 requires at least " + LOYALTY_MIN_NIGHTS + " nights");
      }
      discount =
          (int)
              Math.min(
                  Math.round(stay.getTotalPrice() * LOYALTY_DISCOUNT_RATE),
                  LOYALTY_DISCOUNT_CAP);
    }

    stay.setDiscount(discount);
    stay.setFinalAmount(stay.getTotalPrice() + stay.getTotalFee() - discount);
    stay.setStatus(StayStatus.COMPLETED);
    return stayRepository.save(stay);
  }

  @Transactional(readOnly = true)
  public DailyReportResponse dailyReport(String rawDate) {
    LocalDate date = parseStrictDate(rawDate, "date");

    List<CapacityInfo> capacity =
        List.of(
            capacityInfo(KennelType.SMALL, date),
            capacityInfo(KennelType.LARGE, date));

    Object[] row = stayRepository.revenueSummary(date);
    int completedCount = ((Number) row[0]).intValue();
    int totalRevenue = ((Number) row[1]).intValue();
    int totalRescheduleFee = ((Number) row[2]).intValue();
    int totalDiscount = ((Number) row[3]).intValue();
    int totalFinalAmount = ((Number) row[4]).intValue();

    return new DailyReportResponse(
        date.toString(),
        capacity,
        completedCount,
        totalRevenue,
        totalRescheduleFee,
        totalDiscount,
        totalFinalAmount);
  }

  private CapacityInfo capacityInfo(KennelType type, LocalDate date) {
    long used =
        stayRepository.countByKennelTypeAndCheckInDateAndStatus(
            type, date, StayStatus.BOOKED);
    return new CapacityInfo(
        type.name(), MAX_CAPACITY_PER_TYPE, (int) used, MAX_CAPACITY_PER_TYPE - (int) used);
  }

  private void assertCapacityAvailable(KennelType kennelType, LocalDate checkInDate) {
    long used =
        stayRepository.countByKennelTypeAndCheckInDateAndStatus(
            kennelType, checkInDate, StayStatus.BOOKED);
    if (used >= MAX_CAPACITY_PER_TYPE) {
      throw new ApiException(
          HttpStatus.CONFLICT,
          "No available "
              + kennelType
              + " kennel slot on "
              + checkInDate
              + " (capacity "
              + MAX_CAPACITY_PER_TYPE
              + ")");
    }
  }

  private int computeRescheduleFee(int totalPrice, long daysBefore) {
    if (daysBefore >= 3) {
      return 0;
    }
    if (daysBefore >= 1) {
      return (int) Math.round(totalPrice * FEE_RATE_1_2_DAYS);
    }
    return (int) Math.round(totalPrice * FEE_RATE_SAME_DAY);
  }

  private Stay findStayOrThrow(Long stayId) {
    return stayRepository
        .findById(stayId)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Stay not found: " + stayId));
  }

  private String normalizePetName(String rawPetName) {
    if (rawPetName == null) {
      return null;
    }
    String trimmed = rawPetName.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }

  private StayStatus parseStatus(String rawStatus) {
    if (rawStatus == null || rawStatus.isBlank()) {
      return null;
    }
    String value = rawStatus.trim().toUpperCase();
    try {
      return StayStatus.valueOf(value);
    } catch (IllegalArgumentException ex) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST,
          "Invalid status: "
              + rawStatus
              + ". Allowed values: BOOKED, CANCELLED, COMPLETED");
    }
  }

  private KennelType parseKennelType(String rawKennelType) {
    if (rawKennelType == null || rawKennelType.isBlank()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "kennelType is required");
    }
    try {
      return KennelType.valueOf(rawKennelType.trim().toUpperCase());
    } catch (IllegalArgumentException ex) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST, "Invalid kennelType: " + rawKennelType
              + ". Allowed values: SMALL, LARGE");
    }
  }

  private LocalDate parseCheckInDate(String rawDate) {
    LocalDate date = parseStrictDate(rawDate, "checkInDate");
    if (date.isBefore(today)) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST,
          "checkInDate must not be before today (" + today + "): " + rawDate);
    }
    return date;
  }

  private LocalDate parseStrictDate(String rawDate, String fieldName) {
    if (rawDate == null || rawDate.isBlank()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " is required (YYYY-MM-DD)");
    }
    try {
      return LocalDate.parse(rawDate.trim(), STRICT_DATE);
    } catch (DateTimeParseException ex) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST,
          fieldName + " must be a valid date in YYYY-MM-DD format: " + rawDate);
    }
  }

  private String requireNonBlank(String value, String fieldName) {
    if (value == null || value.trim().isEmpty()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " must not be blank");
    }
    return value.trim();
  }
}
