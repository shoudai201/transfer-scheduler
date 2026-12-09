package com.example.transfer.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;

/** 営業日カレンダーの 1 日。 */
@Entity
@Table(name = "business_calendar")
public class BusinessCalendarDay {

    @Id
    @Column(name = "cal_date")
    private LocalDate date;

    @Column(name = "is_business_day", nullable = false)
    private boolean businessDay;

    @Column(name = "note")
    private String note;

    protected BusinessCalendarDay() {
    }

    public BusinessCalendarDay(LocalDate date, boolean businessDay, String note) {
        this.date = date;
        this.businessDay = businessDay;
        this.note = note;
    }

    public LocalDate getDate() {
        return date;
    }

    public boolean isBusinessDay() {
        return businessDay;
    }

    public String getNote() {
        return note;
    }
}
