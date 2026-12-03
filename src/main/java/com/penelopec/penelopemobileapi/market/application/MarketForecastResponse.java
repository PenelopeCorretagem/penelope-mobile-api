package com.penelopec.penelopemobileapi.market.application;

import com.penelopec.penelopemobileapi.market.application.MarketTrendResponse.Neighborhood;
import com.penelopec.penelopemobileapi.market.application.MarketTrendResponse.Snapshot;
import java.math.BigDecimal;
import java.util.Map;

public record MarketForecastResponse(
	long forecastRunId,
	Snapshot trendSnapshot,
	Neighborhood neighborhood,
	String modelVersion,
	int throughYear,
	int targetYear,
	int sampleCount,
	BigDecimal baseMedianPriceSqm,
	BigDecimal predictedChangePct,
	BigDecimal predictedMedianPriceSqm,
	String recommendationSignal,
	Map<String, Object> backtestMetrics
) {
	public record Explanation(String status, String text) {}
}
