package ru.hackathon.hiring.http;

import ru.hackathon.hiring.domain.Actor;

import java.util.Map;

record Request(Actor actor, Map<String, String> pathParameters, byte[] body) {

    String path(String name) {
        return pathParameters.get(name);
    }
}
