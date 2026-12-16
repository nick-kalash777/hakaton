package ru.hackathon.hiring.http;

import java.util.Map;

record Response(int status, Map<String, String> headers, byte[] body) {
}
