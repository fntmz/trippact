const weather = document.querySelector('[data-weather-url]');
const weatherConditions = {
    0: 'Clear', 1: 'Mostly clear', 2: 'Partly cloudy', 3: 'Overcast',
    45: 'Fog', 48: 'Freezing fog',
    51: 'Drizzle', 53: 'Drizzle', 55: 'Heavy drizzle', 56: 'Freezing drizzle', 57: 'Freezing drizzle',
    61: 'Light rain', 63: 'Rain', 65: 'Heavy rain', 66: 'Freezing rain', 67: 'Freezing rain',
    71: 'Light snow', 73: 'Snow', 75: 'Heavy snow', 77: 'Snow grains',
    80: 'Rain showers', 81: 'Rain showers', 82: 'Heavy showers', 85: 'Snow showers', 86: 'Heavy snow showers',
    95: 'Thunderstorm', 96: 'Thunderstorm with hail', 97: 'Heavy thunderstorm', 99: 'Thunderstorm with hail'
};
const weatherDayLabel = new Intl.DateTimeFormat('en-CA', {
    weekday: 'long', month: 'short', day: 'numeric', timeZone: 'UTC'
});
let weatherRequested = false;

function renderWeather(daily) {
    const forecast = weather.querySelector('[data-weather-forecast]');
    const packing = weather.querySelector('[data-weather-packing]');
    const packingStatus = weather.querySelector('[data-weather-packing-status]');
    const dayTemplate = weather.querySelector('[data-weather-day]');
    const days = Array.isArray(daily?.time) ? daily.time : [];
    const suggestions = new Set();

    const rows = days.flatMap((date, index) => {
        const day = new Date(`${date}T00:00:00Z`);
        const high = daily.temperature_2m_max?.[index];
        const low = daily.temperature_2m_min?.[index];
        if (Number.isNaN(day.getTime()) || !Number.isFinite(high) || !Number.isFinite(low)) {
            return [];
        }

        const code = daily.weather_code?.[index];
        const precipitationChance = daily.precipitation_probability_max?.[index];
        if (precipitationChance >= 50 || [51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82].includes(code)) {
            suggestions.add('Rain jacket');
        }
        if (low <= 5) suggestions.add('Warm layers');
        if (high >= 25) suggestions.add('Extra water');

        const row = dayTemplate.content.cloneNode(true);
        const time = row.querySelector('time');
        time.dateTime = date;
        time.textContent = weatherDayLabel.format(day);
        row.querySelector('[data-weather-condition]').textContent = weatherConditions[code] ?? 'Conditions unavailable';
        row.querySelector('[data-weather-high]').textContent = `High ${high} °C`;
        row.querySelector('[data-weather-low]').textContent = `Low ${low} °C`;
        return [row];
    });

    if (rows.length === 0) throw new Error('Forecast unavailable.');

    forecast.replaceChildren(...rows);
    forecast.hidden = false;
    forecast.classList.add('d-grid');
    for (const suggestion of suggestions) {
        const item = document.createElement('li');
        item.className = 'planning-item';
        item.textContent = suggestion;
        packing.append(item);
    }
    packing.hidden = suggestions.size === 0;
    packing.classList.toggle('d-grid', suggestions.size > 0);
    packingStatus.hidden = suggestions.size > 0;
    packingStatus.textContent = 'No weather-based suggestions.';
}

async function loadRoomWeather() {
    if (!weather || weatherRequested || window.location.hash !== '#weather-panel') return;

    weatherRequested = true;
    const status = weather.querySelector('[data-weather-status]');
    const packingStatus = weather.querySelector('[data-weather-packing-status]');
    status.textContent = 'Loading forecast…';
    packingStatus.textContent = 'Suggestions will appear with the forecast.';

    try {
        const response = await fetch(weather.dataset.weatherUrl, { headers: { Accept: 'application/json' } });
        if (response.redirected || response.status === 401) {
            throw new Error('Sign in again to see the forecast.');
        }
        if (!response.headers.get('content-type')?.includes('application/json')) {
            throw new Error('Forecast unavailable.');
        }
        const data = await response.json();
        if (!response.ok) {
            throw new Error(typeof data.error === 'string' ? data.error : 'Forecast unavailable.');
        }
        renderWeather(data.daily);
        status.textContent = 'Forecast loaded.';
        status.className = 'visually-hidden';
    } catch (error) {
        status.textContent = error instanceof TypeError || error instanceof SyntaxError
            ? 'Forecast unavailable. Try reopening the Weather tab.'
            : error.message;
        packingStatus.textContent = 'Suggestions are unavailable.';
        weatherRequested = false;
    }
}

loadRoomWeather();
window.addEventListener('hashchange', loadRoomWeather);
