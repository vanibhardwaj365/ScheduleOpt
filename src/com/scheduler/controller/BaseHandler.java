package com.scheduler.controller;

import com.scheduler.exception.ValidationException;
import com.scheduler.service.SessionManager;
import com.scheduler.util.JsonUtil;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;

/** Shared request handling: headers, login check, responses and errors. */
public abstract class BaseHandler implements HttpHandler {

    @Override
    public final void handle(HttpExchange exchange) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        try {
            process(exchange);
        } catch (ValidationException e) {
            sendResponse(exchange, 400, JsonUtil.errorResponse(e.getMessage()));
        } catch (SQLException e) {
            e.printStackTrace(); // details stay in the server log
            sendResponse(exchange, 500, JsonUtil.errorResponse("Database error. Please try again."));
        } catch (Exception e) {
            e.printStackTrace();
            sendResponse(exchange, 500, JsonUtil.errorResponse("Internal server error."));
        }
    }

    protected abstract void process(HttpExchange exchange) throws IOException, SQLException;

    /** Returns the logged-in user id, or sends 401 and returns -1. */
    protected int requireUser(HttpExchange exchange) throws IOException {
        int userId = SessionManager.userIdFor(exchange.getRequestHeaders().getFirst("X-Auth-Token"));
        if (userId <= 0) {
            sendResponse(exchange, 401, JsonUtil.errorResponse("Authentication required. Please log in."));
        }
        return userId;
    }

    protected void sendResponse(HttpExchange exchange, int status, String text) throws IOException {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }
}
