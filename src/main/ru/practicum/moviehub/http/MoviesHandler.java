package ru.practicum.moviehub.http;

import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;
import com.sun.net.httpserver.HttpExchange;
import ru.practicum.moviehub.model.Movie;
import ru.practicum.moviehub.store.MoviesStore;

import java.io.IOException;
import java.io.InputStream;
import java.time.Year;
import java.util.List;

public class MoviesHandler extends BaseHttpHandler {
    private final Gson gson = new Gson();

    protected static final int CURRENT_YEAR = Year.now().getValue();

    public MoviesHandler(MoviesStore store) {
        super(store);
    }

    @Override
    public void handle(HttpExchange ex) throws IOException {
        String method = ex.getRequestMethod();

        switch (method) {
            case "GET":
                handleGetMovies(ex);
                break;
            case "POST":
                handlePostMovies(ex);
                break;
            default:
                sendError(ex, 405, "Метод не поддерживается", null);
        }

    }

    private void handleGetMovies(HttpExchange ex) throws IOException {
        String query = ex.getRequestURI().getQuery();
        List<Movie> movies;

        if (query != null) {
            String[] params = query.split("&");

            if (params.length > 1) {
                sendError(ex, 400,
                        "Передано больше одного параметра", null);
                return;
            }

            String[] strings = params[0].split("=", 2);

            if (!strings[0].equals("year")) {
                sendError(ex, 400, "Неверный параметр строки запроса",
                        List.of("Ожидался year, получен " + strings[0]));
                return;
            }

            if (strings.length < 2 || strings[1].isBlank()) {
                sendError(ex, 400,
                        "Значение параметра year отсутствует", null);
                return;
            }

            try {
                int year = parseYear(strings[1]);
                if (!isValidYear(year)) {
                    sendError(ex, 400, "Некорректный год фильма",
                            List.of("Год должен принадлежать диапазону от " +
                                    "1888 до " + (CURRENT_YEAR + 1) + " года"));
                    return;
                }
                movies = store.getMoviesByYear(year);
            } catch (NumberFormatException e) {
                sendError(ex, 400, "Неверное значение параметра year",
                        List.of("Значение параметра year должно быть числом"));
                return;
            }

        } else {
            movies = store.getAllMovies();
        }
        String jsonResponse = gson.toJson(movies);
        sendJson(ex, 200, jsonResponse);
    }

    private void handlePostMovies(HttpExchange ex) throws IOException {
        String contentType = ex.getRequestHeaders().getFirst("Content-Type");

        if (contentType == null ||
                !contentType.split(";")[0]
                        .trim()
                        .equalsIgnoreCase("application/json")) {
            sendError(ex, 415, "Неверный формат запроса",
                    List.of("Ожидается Content-Type application/json"));
            return;
        }

        InputStream inputStream = ex.getRequestBody();
        String body = new String(inputStream.readAllBytes(), DEFAULT_CHARSET);
        try {
            Movie movie = gson.fromJson(body, Movie.class);

            if (movie == null) {
                sendError(ex, 400, "Неверный формат JSON", null);
                return;
            }

            if (movie.getTitle() == null || movie.getTitle().isBlank()) {
                sendError(ex, 422, "Некорректное название фильма",
                        List.of("Название не должно быть пустой строкой"));
                return;
            }
            if (movie.getTitle().length() > 100) {
                sendError(ex, 422, "Некорректное название фильма",
                        List.of("Название должно быть не более 100 символов"));
                return;
            }
            if (!isValidYear(movie.getYear())) {
                sendError(ex, 422, "Некорректный год фильма",
                        List.of("Год должен принадлежать диапазону от " +
                                "1888 до " + (CURRENT_YEAR + 1) + " года"));
                return;
            }

            Movie createdMovie = store.addMovie(movie);
            sendJson(ex, 201, gson.toJson(createdMovie));
        } catch (JsonSyntaxException e) {
            sendError(ex, 400, "Неверный формат JSON",
                    List.of("Тело запроса должно содержать корректный JSON"));
        }
    }

    private int parseYear(String value) {
        return Integer.parseInt(value);
    }

    private boolean isValidYear(int year) {
        return year >= 1888 && year <= (CURRENT_YEAR + 1);
    }
}
