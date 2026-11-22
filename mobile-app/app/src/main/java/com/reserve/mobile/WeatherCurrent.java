package com.reserve.mobile;

public final class WeatherCurrent {

    private final double temperatureCelsius;
    private final String condition;
    private final double feelsLikeCelsius;
    private final double windMetersPerSecond;
    private final long sunsetEpochSeconds;

    public WeatherCurrent(double temperatureCelsius, String condition, double feelsLikeCelsius,
                          double windMetersPerSecond, long sunsetEpochSeconds) {
        this.temperatureCelsius = temperatureCelsius;
        this.condition = condition;
        this.feelsLikeCelsius = feelsLikeCelsius;
        this.windMetersPerSecond = windMetersPerSecond;
        this.sunsetEpochSeconds = sunsetEpochSeconds;
    }

    public double getTemperatureCelsius() {
        return temperatureCelsius;
    }

    public String getCondition() {
        return condition;
    }

    public double getFeelsLikeCelsius() {
        return feelsLikeCelsius;
    }

    public double getWindMetersPerSecond() {
        return windMetersPerSecond;
    }

    public long getSunsetEpochSeconds() {
        return sunsetEpochSeconds;
    }
}
