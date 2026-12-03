package com.penelopec.penelopemobileapi.market.application;

import java.util.Optional;

public interface MarketForecastExplainer {
	Optional<String> explain(MarketForecastResponse forecast);
}
