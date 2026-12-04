package model;

import java.time.LocalDateTime;

public class Appointment {
    private int id;
    private String customerName;
    private int barberId;
    private int serviceId;
    private LocalDateTime appointmentTime;
    private String status;

    public Appointment(String customerName, int barberId, int serviceId, LocalDateTime appointmentTime) {
        this(0, customerName, barberId, serviceId, appointmentTime, "CONFIRMED");
    }

    public Appointment(int id, String customerName, int barberId, int serviceId, LocalDateTime appointmentTime, String status) {
        setCustomerName(customerName);
        setBarberId(barberId);
        setServiceId(serviceId);
        setAppointmentTime(appointmentTime);
        setStatus(status);
        this.id = id;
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
}