// C++20 Weather Engine: simulate simple weather data and output JSON to stdout.
// No raw pointers; uses <random> and standard library types only.

#include <chrono>
#include <iomanip>
#include <iostream>
#include <random>
#include <sstream>
#include <string>

struct WeatherData {
    double temperatureCelsius;
    double humidityPercent;
    double windSpeedKph;
    std::string condition;
    std::string timestampIso;
};

class WeatherEngine {
public:
    WeatherEngine()
        : rng_(std::random_device{}()),
          tempDist_(15.0, 10.0),
          humidityDist_(40.0, 40.0),
          windDist_(5.0, 8.0),
          conditionDist_(0, static_cast<int>(kConditionsCount - 1)) {}

    WeatherData generate() {
        WeatherData data{};
        data.temperatureCelsius = clamp(tempDist_(rng_), -20.0, 45.0);
        data.humidityPercent = clamp(humidityDist_(rng_), 0.0, 100.0);
        data.windSpeedKph = clamp(windDist_(rng_), 0.0, 120.0);
        data.condition = conditions_[static_cast<std::size_t>(conditionDist_(rng_))];
        data.timestampIso = currentIsoTimestamp();
        return data;
    }

    static void printAsJson(const WeatherData& data) {
        // Very small, controlled JSON builder to avoid any external dependency.
        std::cout << "{"
                  << "\"temperatureCelsius\":" << std::fixed << std::setprecision(1) << data.temperatureCelsius
                  << ",\"humidityPercent\":" << std::fixed << std::setprecision(1) << data.humidityPercent
                  << ",\"windSpeedKph\":" << std::fixed << std::setprecision(1) << data.windSpeedKph
                  << ",\"condition\":\"" << escapeJsonString(data.condition) << "\""
                  << ",\"timestampIso\":\"" << escapeJsonString(data.timestampIso) << "\""
                  << "}";
    }

private:
    std::mt19937 rng_;
    std::normal_distribution<double> tempDist_;
    std::normal_distribution<double> humidityDist_;
    std::normal_distribution<double> windDist_;
    std::uniform_int_distribution<int> conditionDist_;

    inline static constexpr std::size_t kConditionsCount = 5;
    inline static const std::string conditions_[kConditionsCount] = {
        "Sunny", "Cloudy", "Rainy", "Windy", "Stormy"
    };

    static std::string currentIsoTimestamp() {
        using clock = std::chrono::system_clock;
        const auto now = clock::now();
        const auto timeT = clock::to_time_t(now);
        std::tm tm{};
#if defined(_WIN32)
        gmtime_s(&tm, &timeT);
#else
        gmtime_r(&timeT, &tm);
#endif
        std::ostringstream oss;
        oss << std::put_time(&tm, "%Y-%m-%dT%H:%M:%SZ");
        return oss.str();
    }

    template <typename T>
    static T clamp(const T& value, const T& min, const T& max) {
        if (value < min) return min;
        if (value > max) return max;
        return value;
    }

    static std::string escapeJsonString(const std::string& input) {
        std::ostringstream ss;
        for (char c : input) {
            switch (c) {
                case '\"': ss << "\\\""; break;
                case '\\': ss << "\\\\"; break;
                case '\b': ss << "\\b"; break;
                case '\f': ss << "\\f"; break;
                case '\n': ss << "\\n"; break;
                case '\r': ss << "\\r"; break;
                case '\t': ss << "\\t"; break;
                default:
                    if (static_cast<unsigned char>(c) < 0x20) {
                        ss << "\\u"
                           << std::hex << std::uppercase << std::setw(4) << std::setfill('0')
                           << static_cast<int>(static_cast<unsigned char>(c));
                    } else {
                        ss << c;
                    }
            }
        }
        return ss.str();
    }
};

int main() {
    WeatherEngine engine;
    const WeatherData data = engine.generate();
    WeatherEngine::printAsJson(data);
    return 0;
}


