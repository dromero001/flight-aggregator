package com.flightaggregator.application.port.in;

/** What a search asks for: its filters and its sort order. */
public record SearchCriteria(SearchFilters filters, SortOrder sort) {}
