package com.kehribar.hotel.dto;

import java.util.Map;

public record ErrorResponse(String message, Map<String, String> fields) {
}
