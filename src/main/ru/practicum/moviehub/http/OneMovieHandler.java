package ru.practicum.moviehub.http;

import com.google.gson.Gson;
import com.sun.net.httpserver.HttpExchange;
import ru.practicum.moviehub.model.Movie;
import ru.practicum.moviehub.store.MoviesStore;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

public class OneMovieHandler extends BaseHttpHandler {
    private final Gson gson = new Gson();

    public OneMovieHandler(MoviesStore store) {
        super(store);
    }

    @Override
    public void handle(HttpExchange ex) throws IOException {
        String method = ex.getRequestMethod();

        switch (method) {
            case "GET":
                handleGetMovieById(ex);
                break;
            case "DELETE":
                handleDeleteMovieById(ex);
                break;
            default:
                sendError(ex, 405, "Метод не поддерживается", null);
        }
    }

    private void handleGetMovieById(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        String[] params = path.split("/");
        if (params.length != 3) {
            sendError(ex, 400, "Неверный путь запроса", null);
            return;
        }
        try {
            long id = Long.parseLong(params[2]);
            Optional<Movie> movie = store.getMovieById(id);
            if (movie.isEmpty()) {
                sendError(ex, 404, "Фильм с таким id отсутствует", null);
                return;
            }
            String jsonResponse = gson.toJson(movie.get());
            sendJson(ex, 200, jsonResponse);
        } catch (NumberFormatException e) {
            sendError(ex, 400, "Неверное значение параметра id",
                    List.of("Значение параметра id должно быть числом"));
        }
    }

    private void handleDeleteMovieById(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        String[] params = path.split("/");
        if (params.length != 3) {
            sendError(ex, 400, "Неверный путь запроса", null);
            return;
        }
        try {
            long id = Long.parseLong(params[2]);
            if (!store.deleteMovieById(id)) {
                sendError(ex, 404, "Фильм с таким id отсутствует", null);
                return;
            }
            sendNoContent(ex);
        } catch (NumberFormatException e) {
            sendError(ex, 400, "Неверное значение параметра id",
                    List.of("Значение параметра id должно быть числом"));
        }
    }
}
