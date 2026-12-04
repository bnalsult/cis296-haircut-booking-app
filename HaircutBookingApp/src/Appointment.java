package model;

import java.time.LocalDateTime;

public class Appointment {
    private int id;
    private String customerName;
    private int barberId;
    private int serviceId;
    private LocalDateTime appointmentTime;
    private String status;
    private Integer rewardId;     // reward redeemed on this booking, or null
    private int pointsSpent;      // points spent on that reward (refunded if the booking is cancelled)
    private Double finalPrice;    // price after any reward; null for bookings made before prices were stored

    public Appointment(String customerName, int barberId, int serviceId, LocalDateTime appointmentTime) {
        this.customerName = customerName;
        this.barberId = barberId;
        this.serviceId = serviceId;
        this.appointmentTime = appointmentTime;
        this.status = "CONFIRMED";
    }

    public Appointment(int id, String customerName, int barberId, int serviceId, LocalDateTime appointmentTime, String status) {
        this(id, customerName, barberId, serviceId, appointmentTime, status, null, 0, null);
    }

    public Appointment(int id, String customerName, int barberId, int serviceId, LocalDateTime appointmentTime,
                       String status, Integer rewardId, int pointsSpent, Double finalPrice) {
        this.id = id;
        this.customerName = customerName;
        this.barberId = barberId;
        this.serviceId = serviceId;
        this.appointmentTime = appointmentTime;
        this.status = status;
        this.rewardId = rewardId;
        this.pointsSpent = pointsSpent;
        this.finalPrice = finalPrice;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }

    public int getBarberId() { return barberId; }
    public void setBarberId(int barberId) { this.barberId = barberId; }

    public int getServiceId() { return serviceId; }
    public void setServiceId(int serviceId) { this.serviceId = serviceId; }

    public LocalDateTime getAppointmentTime() { return appointmentTime; }
    public void setAppointmentTime(LocalDateTime appointmentTime) { this.appointmentTime = appointmentTime; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Integer getRewardId() { return rewardId; }
    public void setRewardId(Integer rewardId) { this.rewardId = rewardId; }

    public int getPointsSpent() { return pointsSpent; }
    public void setPointsSpent(int pointsSpent) { this.pointsSpent = pointsSpent; }

    public Double getFinalPrice() { return finalPrice; }
    public void setFinalPrice(Double finalPrice) { this.finalPrice = finalPrice; }
}
