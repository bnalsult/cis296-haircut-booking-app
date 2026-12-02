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
        this.customerName = customerName;
        this.barberId = barberId;
        this.serviceId = serviceId;
        this.appointmentTime = appointmentTime;
        this.status = "CONFIRMED";
    }

    public Appointment(int id, String customerName, int barberId, int serviceId, LocalDateTime appointmentTime, String status) {
        this.id = id;
        this.customerName = customerName;
        this.barberId = barberId;
        this.serviceId = serviceId;
        this.appointmentTime = appointmentTime;
        this.status = status;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getCustomerName() {
        return customerName;
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }

    public int getBarberId() {
        return barberId;
    }

    public void setBarberId(int barberId) {
        this.barberId = barberId;
    }

    public int getServiceId() {
        return serviceId;
    }

    public void setServiceId(int serviceId) {
        this.serviceId = serviceId;
    }

    public LocalDateTime getAppointmentTime() {
        return appointmentTime;
    }

    public void setAppointmentTime(LocalDateTime appointmentTime) {
        this.appointmentTime = appointmentTime;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}