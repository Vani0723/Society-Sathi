package com.societystaff.dto;

import com.societystaff.model.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** All request/response shapes of the REST API. Entities never leave the service layer. */
public final class Dtos {

    private Dtos() {
    }

    // ---------- auth ----------

    public record LoginRequest(@NotBlank String phone, @NotBlank String password) {
    }

    public record RegisterRequest(
            @NotBlank @Size(max = 80) String name,
            @NotBlank @Pattern(regexp = "\\d{10}", message = "must be a 10-digit mobile number") String phone,
            @NotBlank @Size(min = 6, max = 100) String password,
            @NotNull Role role,
            // resident
            Long societyId,
            @Size(max = 20) String flatNumber,
            // staff
            StaffCategory category,
            @Min(0) @Max(60) Integer experienceYears,
            @Min(0) Integer expectedMonthlyRate,
            @Size(max = 80) String hometown,
            @Size(max = 200) String skills,
            @Size(max = 1000) String about,
            List<Long> societyIds,
            @Min(0) Integer dailyRate,
            @Min(0) Integer perVisitRate,
            List<DayOfWeek> workingDays,
            List<TimeSlot> freeSlots,
            // resident: codes are emailed here
            @Email(message = "doesn't look like an email address") @Size(max = 120) String email,
            // staff: how much work they take
            @Min(1) @Max(50) Integer maxFlats,
            @Min(1) @Max(20) Integer maxJobsPerDay) {
    }

    public record UserDto(Long id, String name, String phone, Role role,
                          Long societyId, String societyName, String flatNumber, Long staffProfileId,
                          AccountStatus status, LocalDateTime createdAt,
                          String alternatePhone, ResidentType residentType,
                          String email, boolean emailVerified, boolean mustChangePassword) {
    }

    /** token is null while the email still has to be verified; then verification says where the code went. */
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    public record AuthResponse(String token, UserDto user, Verification verification) {
        public AuthResponse(String token, UserDto user) {
            this(token, user, null);
        }
    }

    /** demoCode is only filled when the server has no email service (demo mode). */
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    public record Verification(String phone, String emailMasked, String demoCode, int resendInSeconds) {
    }

    public record PhoneRequest(@NotBlank @Pattern(regexp = "\\d{10}", message = "must be a 10-digit mobile number") String phone) {
    }

    public record VerifyCodeRequest(@NotBlank String phone, @NotBlank @Size(max = 10) String code) {
    }

    public record ResetPasswordRequest(@NotBlank String phone, @NotBlank @Size(max = 10) String code,
                                       @NotBlank @Size(min = 6, max = 100) String newPassword) {
    }

    /** First login with a temporary password. */
    public record SetPasswordRequest(@NotBlank @Size(min = 6, max = 100) String newPassword) {
    }

    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    public record ForgotPasswordResult(String message, String emailMasked, String demoCode, Integer resendInSeconds) {
    }

    // ---------- societies ----------

    public record SocietyDto(Long id, String name, String address, String city) {
    }

    // ---------- staff ----------

    public record StaffDto(Long id, Long userId, String name, String phone, StaffCategory category,
                           String skills, Integer experienceYears, Integer expectedMonthlyRate,
                           String hometown, String about, boolean availableForWork,
                           boolean onLeave, LocalDate leaveUntil, List<SocietyDto> societies,
                           boolean verified, String verifiedBy,
                           Integer dailyRate, Integer perVisitRate,
                           List<DayOfWeek> workingDays, List<TimeSlot> freeSlots,
                           DayStatus statusOnDate, List<DayAvailability> nextDays,
                           // capacity, on the searched date: regular flats and one-time jobs
                           int maxFlats, int flatsTaken, int maxJobsPerDay, int jobsOnDate,
                           // when they may be booked (7 AM / 9 AM to 9 PM)
                           java.time.LocalTime workStart, java.time.LocalTime workEnd) {
    }

    /** Availability of a staff member on one date. */
    public enum DayStatus { AVAILABLE, OFF_DAY, ON_LEAVE, FULLY_BOOKED }

    /** One day of the 7-day strip: overall status, plus flats and one-time jobs already taken that day. */
    public record DayAvailability(LocalDate date, DayStatus status, int flatsTaken, int jobsTaken) {
    }

    public record StaffProfileUpdate(
            @NotNull StaffCategory category,
            @Size(max = 200) String skills,
            @Min(0) @Max(60) Integer experienceYears,
            @Min(0) Integer expectedMonthlyRate,
            @Size(max = 80) String hometown,
            @Size(max = 1000) String about,
            boolean availableForWork,
            List<Long> societyIds,
            @Min(0) Integer dailyRate,
            @Min(0) Integer perVisitRate,
            List<DayOfWeek> workingDays,
            List<TimeSlot> freeSlots,
            @Min(1) @Max(50) Integer maxFlats,
            @Min(1) @Max(20) Integer maxJobsPerDay) {
    }

    public record LeaveRequest(@NotNull LocalDate fromDate, @NotNull LocalDate toDate, @Size(max = 200) String reason) {
    }

    public record LeaveDto(Long id, LocalDate fromDate, LocalDate toDate, String reason) {
    }

    // ---------- engagements (hiring) ----------

    /**
     * @param alreadyWorking true when the resident records a person who already works for them
     *                       (start date may then be in the past). The staff member still has to confirm.
     */
    public record EngagementRequest(@NotNull Long staffId, @NotNull EngagementType type,
                                    @NotNull LocalDate startDate, LocalDate endDate,
                                    @Size(max = 100) String timing, @Size(max = 1000) String note,
                                    Boolean alreadyWorking,
                                    java.time.LocalTime visitTime, java.time.LocalTime secondVisitTime,
                                    // the rate the resident saw for this booking type; checked against the staff's current rate
                                    @Min(0) Integer price) {
    }

    public record EngagementDto(Long id, EngagementType type, EngagementStatus status,
                                LocalDate startDate, LocalDate endDate, String timing, String note,
                                Long residentId, String residentName, String residentPhone,
                                String flatNumber, String societyName, StaffDto staff,
                                LocalDateTime createdAt,
                                java.time.LocalTime visitTime, java.time.LocalTime secondVisitTime,
                                Integer rate) {
    }

    // ---------- gate ----------

    public record GateEntryRequest(@NotNull Long staffId, @Size(max = 200) String note) {
    }

    public record GateLogDto(Long id, Long staffId, String staffName, String staffPhone, StaffCategory category,
                             String societyName, LocalDateTime entryTime, LocalDateTime exitTime,
                             String note, String recordedBy) {
    }

    public record GatePassDto(String code, String qrText, Instant expiresAt, long validSeconds) {
    }

    public record ScanRequest(@NotBlank @Size(max = 64) String code) {
    }

    public enum ScanAction { ENTRY, EXIT }

    /** Result of scanning a gate pass: what was recorded and who it was, so the guard can match the face. */
    /** warning: e.g. arriving outside the hours staff may work. */
    public record ScanResult(ScanAction action, GateLogDto log, StaffDto staff, String warning) {
    }

    /** What a resident sees on the home screen for each of their staff today. */
    public enum TodayStatus { NOT_ARRIVED, INSIDE, LEFT, ON_LEAVE }

    public record MyStaffToday(EngagementDto engagement, TodayStatus status,
                               LocalDateTime entryTime, LocalDateTime exitTime) {
    }

    // ---------- society admin ----------

    public record CreateGuardRequest(
            @NotBlank @Size(max = 80) String name,
            @NotBlank @Pattern(regexp = "\\d{10}", message = "must be a 10-digit mobile number") String phone,
            @NotBlank @Size(min = 6, max = 100) String password) {
    }

    /** Admin adds a new resident; a temporary password goes to them by email. */
    public record CreateResidentRequest(
            @NotBlank @Size(max = 80) String name,
            @NotBlank @Pattern(regexp = "\\d{10}", message = "must be a 10-digit mobile number") String phone,
            @NotBlank @Size(max = 20) String flatNumber,
            @NotBlank @Email(message = "doesn't look like an email address") @Size(max = 120) String email) {
    }

    /** sentTo is set when the email went out; demoPassword and messageText only when it didn't, so the admin can pass them on. */
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    public record ResidentCredentials(UserDto user, boolean emailSent, String sentTo, String demoPassword, String messageText, LocalDateTime validUntil) {
    }

    public record AdminSummary(String societyName, long pendingResidents, long residents, long guards,
                               long staffServing, long verifiedStaff, long insideNow, long entriesToday) {
    }

    // ---------- notifications ----------

    public record NotificationDto(Long id, String message, boolean seen, LocalDateTime createdAt) {
    }

    public record NotificationList(long unread, List<NotificationDto> items) {
    }

    // ---------- profile ----------

    public record ProfileUpdate(
            @NotBlank @Size(max = 80) String name,
            @Pattern(regexp = "^$|\\d{10}", message = "must be a 10-digit mobile number") String alternatePhone,
            ResidentType residentType) {
    }

    public record PasswordChange(@NotBlank String currentPassword, @NotBlank @Size(min = 6, max = 100) String newPassword) {
    }

    // ---------- society: directory ----------

    public record ContactDto(Long id, String name, String title, String phone, ContactCategory category, String hours) {
    }

    public record ContactRequest(
            @NotBlank @Size(max = 80) String name,
            @Size(max = 80) String title,
            @NotBlank @Pattern(regexp = "[0-9+\\- ]{3,20}", message = "must be a phone number") String phone,
            @NotNull ContactCategory category,
            @Size(max = 80) String hours) {
    }

    public record GuardContact(Long id, String name, String phone) {
    }

    public record DirectoryDto(SocietyDto society, List<ContactDto> contacts, List<GuardContact> securityTeam) {
    }

    // ---------- society: clubhouse ----------

    /**
     * @param myAccess      for residents: may this resident use it (always true if not members-only)
     * @param myValidUntil  for residents with a membership: its expiry (null = none)
     * @param memberCount   member flats (admins and guards only)
     */
    public record AmenityDto(Long id, String name, AmenityType type, String location, String timings, String rules,
                             boolean membersOnly, AmenityStatus status, String statusNote,
                             Boolean myAccess, LocalDate myValidUntil, Long memberCount,
                             boolean myRequestPending, Long pendingRequests,
                             Integer feeMonthly, Integer feeQuarterly, Integer feeYearly) {
    }

    public record AmenityRequest(
            @NotBlank @Size(max = 80) String name,
            @NotNull AmenityType type,
            @Size(max = 120) String location,
            @Size(max = 120) String timings,
            @Size(max = 1000) String rules,
            boolean membersOnly,
            @NotNull AmenityStatus status,
            @Size(max = 200) String statusNote,
            @Min(0) @Max(1_000_000) Integer feeMonthly,
            @Min(0) @Max(1_000_000) Integer feeQuarterly,
            @Min(0) @Max(1_000_000) Integer feeYearly) {
    }

    public record MemberDto(Long id, String flatNumber, LocalDate validUntil, boolean active, List<String> residents,
                            boolean pending, String membershipNo, String requestedBy, LocalDateTime requestedAt,
                            MembershipSource source, Integer paidAmount, LocalDateTime paidAt) {
    }

    /** Admin uploads the office's member list (parsed from CSV in the browser). */
    public record MemberImport(@NotNull @Size(max = 5000) List<@Valid MemberImportRow> rows) {
    }

    public record MemberImportRow(@Size(max = 30) String flat, @Size(max = 40) String membershipNo, LocalDate validUntil) {
    }

    public record ImportResult(int added, int updated, int unchanged, int claimsApproved, List<String> problems) {
    }

    /** Join or renew for 1, 3 or 12 months. */
    public record JoinRequest(@Min(1) @Max(12) int months) {
    }

    public record PaymentOrder(Long paymentId, String provider, String orderId, String keyId, int amount, int months,
                               String amenityName, LocalDate validUntil, String name, String phone) {
    }

    public record PaymentConfirm(String razorpayOrderId, String razorpayPaymentId, String razorpaySignature) {
    }

    public record PaymentResult(String amenityName, int amount, LocalDate validUntil) {
    }

    public record MemberRequest(@NotBlank @Size(max = 20) String flatNumber, LocalDate validUntil,
                                @Size(max = 40) String membershipNo) {
    }

    /** A resident saying "my flat is already a member of this facility". */
    public record MembershipClaim(@Size(max = 40) String membershipNo, LocalDate validUntil) {
    }

    // ---------- society: events & notices ----------

    public record EventDto(Long id, String title, String description, String location,
                           LocalDateTime startTime, LocalDateTime endTime, String createdBy) {
    }

    public record EventRequest(
            @NotBlank @Size(max = 120) String title,
            @Size(max = 2000) String description,
            @Size(max = 120) String location,
            @NotNull LocalDateTime startTime,
            LocalDateTime endTime) {
    }

    public record NoticeDto(Long id, String title, String body, NoticeCategory category, NoticeAudience audience,
                            boolean pinned, String createdBy, LocalDateTime createdAt) {
    }

    public record NoticeRequest(
            @NotBlank @Size(max = 150) String title,
            @NotBlank @Size(max = 3000) String body,
            @NotNull NoticeCategory category,
            @NotNull NoticeAudience audience,
            boolean pinned) {
    }

    // ---------- web push ----------

    public record PushKeys(@NotBlank @Size(max = 120) String p256dh, @NotBlank @Size(max = 40) String auth) {
    }

    /** Same shape as the browser's PushSubscription.toJSON(). */
    public record PushSubscribeRequest(@NotBlank @Size(max = 700) String endpoint, @NotNull @jakarta.validation.Valid PushKeys keys) {
    }

    public record PushUnsubscribeRequest(@NotBlank @Size(max = 700) String endpoint) {
    }

    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    public record ApiError(String message, String code) {
    }
}
