package com.flightaggregator.application.port.in;

import com.flightaggregator.domain.Money;
import java.time.LocalDate;
import java.util.Optional;

public record DayPrice(LocalDate date, Optional<Money> lowestPrice) {}
