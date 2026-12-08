package com.nhd.utilities.crawler;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDate;

public record HolidayRow(
    @JsonProperty("tradingDate") @JsonFormat(pattern = "dd-MMM-yyyy") LocalDate holidayDate,
    String weekDay,
    String description
) {}
