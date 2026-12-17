package com.flightaggregator.application.port.in;

import java.util.List;

public interface PriceCalendar {

  List<DayPrice> week(CalendarQuery query) throws InventoryUnavailableException;
}
