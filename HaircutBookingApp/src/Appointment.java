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
        this(0, customerName, barberId, serviceId, appointmentTime, "CONFIRMED");
    }

    public Appointment(int id, String customerName, int barberId, int serviceId, LocalDateTime appointmentTime, String status) {
        this(id, customerName, barberId, serviceId, appointmentTime, status, null, 0, null);
    }

    public Appointment(int id, String customerName, int barberId, int serviceId, LocalDateTime appointmentTime,
                       String status, Integer rewardId, int pointsSpent, Double finalPrice) {
        setCustomerName(customerName);
        setBarberId(barberId);
        setServiceId(serviceId);
        setAppointmentTime(appointmentTime);
        setStatus(status);
        this.id = id;
        this.rewardId = rewardId;
        this.pointsSpent = pointsSpent;
        this.finalPrice = finalPrice;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) {
        if (customerName == null || customerName.trim().isEmpty()) {
            throw new IllegalArgumentException("Customer name cannot be blank.");
        }
        this.customerName = customerName.trim();
    }

    public int getBarberId() { return barberId; }
    public void setBarberId(int barberId) {
        if (barberId <= 0) {
            throw new IllegalArgumentException("Invalid barber ID.");
        }
        this.barberId = barberId;
    }

    public int getServiceId() { return serviceId; }
    public void setServiceId(int serviceId) {
        if (serviceId <= 0) {
            throw new IllegalArgumentException("Invalid service ID.");
        }
        this.serviceId = serviceId;
    }

    public LocalDateTime getAppointmentTime() { return appointmentTime; }
    public void setAppointmentTime(LocalDateTime appointmentTime) {
        if (appointmentTime == null) {
            throw new IllegalArgumentException("Appointment time cannot be null.");
        }
        this.appointmentTime = appointmentTime;
    }

    public String getStatus() { return status; }
    public void setStatus(String status) {
        if (status == null || (!status.equalsIgnoreCase("CONFIRMED") && !status.equalsIgnoreCase("CANCELLED"))) {
            throw new IllegalArgumentException("Status must be either CONFIRMED or CANCELLED.");
        }
        this.status = status.toUpperCase();
    }

    public Integer getRewardId() { return rewardId; }
    public void setRewardId(Integer rewardId) { this.rewardId = rewardId; }

    public int getPointsSpent() { return pointsSpent; }
    public void setPointsSpent(int pointsSpent) { this.pointsSpent = pointsSpent; }

    public Double getFinalPrice() { return finalPrice; }
    public void setFinalPrice(Double finalPrice) { this.finalPrice = finalPrice; }
}
