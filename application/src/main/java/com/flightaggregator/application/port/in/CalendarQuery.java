package com.flightaggregator.application.port.in;

import java.time.LocalDate;

public record CalendarQuery(SearchFilters filters, LocalDate firstDay) {}
