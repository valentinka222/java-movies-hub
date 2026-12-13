package ru.practicum.moviehub.http;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.*;
import ru.practicum.moviehub.api.ErrorResponse;
import ru.practicum.moviehub.model.Movie;
import ru.practicum.moviehub.store.MoviesStore;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static ru.practicum.moviehub.http.MoviesHandler.CURRENT_YEAR;

public class MoviesApiTest {
    private static MoviesServer server;
    private static HttpClient client;
    private static MoviesStore store;
    private static final String BASE_URL = "http://localhost:8080";

    private HttpResponse<String> sendRequest(HttpRequest request)
            throws IOException, InterruptedException {
        return client.send(
                request,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
        );
    }

    private HttpRequest createPostRequest(String json, String contentType) {
        return HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/movies"))
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .header("Content-Type", contentType)
                .build();
    }

    private HttpRequest createGetRequest(String path) {
        return HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + path))
                .GET()
                .build();
    }

    private HttpRequest createGetByIdRequest(String id) {
        return HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/movies/" + id))
                .GET()
                .build();
    }

    private HttpRequest createDeleteByIdRequest(String id) {
        return HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/movies/" + id))
                .DELETE()
                .build();
    }

    @BeforeAll
    static void beforeAll() throws IOException {
        store = new MoviesStore();
        server = new MoviesServer(store, 8080);
        server.start();
        client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2))
                .build();
    }

    @BeforeEach
    void beforeEach() {
        store.clear();
    }

    @AfterAll
    static void afterAll() {
        server.stop();
    }

    @DisplayName("Возвращает пустой список, если нет фильмов")
    @Test
    void getMovies_whenEmpty_returnsEmptyArray() throws Exception {
        HttpRequest req = createGetRequest("/movies");

        HttpResponse<String> resp = sendRequest(req);

        int responseCode = resp.statusCode();
        String responseBody = resp.body().trim();

        assertEquals(200, responseCode, "Код ответа должен быть 200");
        assertEquals("[]", responseBody, "Тело ответа должно быть пустым массивом");
    }

    @DisplayName("Возвращает список с ранее добавленными фильмами")
    @Test
    void getAllMovies() throws Exception {
        Movie movie1 = new Movie("Матрица", 1998);
        Movie movie2 = new Movie("Аватар", 2009);
        Movie movie3 = new Movie("Властелин колец", 2001);

        store.addMovie(movie1);
        store.addMovie(movie2);
        store.addMovie(movie3);

        HttpRequest req = createGetRequest("/movies");

        HttpResponse<String> resp = sendRequest(req);

        String responseBody = resp.body().trim();

        String jsonString = "[{\"id\":1,\"title\":\"Матрица\",\"year\":1998}," +
                "{\"id\":2,\"title\":\"Аватар\",\"year\":2009}," +
                "{\"id\":3,\"title\":\"Властелин колец\",\"year\":2001}]";

        assertEquals(200, resp.statusCode(), "Код ответа должен быть 200");
        assertEquals(jsonString, responseBody, "Тело ответа - три фильма");
    }

    @DisplayName("Возвращает фильмы указанного года")
    @Test
    void getAllMoviesFilteredByYear() throws Exception {
        Movie movie1 = new Movie("Матрица", 1998);
        Movie movie2 = new Movie("Аватар", 1998);
        Movie movie3 = new Movie("Властелин колец", 2001);

        store.addMovie(movie1);
        store.addMovie(movie2);
        store.addMovie(movie3);

        HttpRequest req = createGetRequest("/movies?year=1998");

        HttpResponse<String> resp = sendRequest(req);

        assertEquals(200, resp.statusCode(), "Код ответа должен быть 200");

        JsonArray movies = JsonParser.parseString(resp.body()).getAsJsonArray();
        assertEquals(2, movies.size(), "Тело ответа должно содержать два фильма");

        for (JsonElement element : movies) {
            int year = element.getAsJsonObject()
                    .get("year")
                    .getAsInt();
            assertEquals(1998, year, "Год должен быть равен 1998");
        }
    }

    @DisplayName("Возвращает пустой список, если фильмов с таким годом нет")
    @Test
    void getMovies_whenYearKeyIsEmpty_returnsEmptyArray() throws Exception {
        Movie movie1 = new Movie("Матрица", 1998);
        Movie movie2 = new Movie("Аватар", 2009);
        Movie movie3 = new Movie("Властелин колец", 2001);

        store.addMovie(movie1);
        store.addMovie(movie2);
        store.addMovie(movie3);

        HttpRequest req = createGetRequest("/movies?year=2000");

        HttpResponse<String> resp = sendRequest(req);

        String responseBody = resp.body().trim();

        assertEquals(200, resp.statusCode(), "Код ответа должен быть 200");
        assertEquals("[]", responseBody, "Тело ответа должно быть пустым массивом");
    }

    @DisplayName("Возвращает ошибку, если параметр year не число")
    @Test
    void returnErrorWhenYearIsNotNumber() throws Exception {
        Movie movie1 = new Movie("Матрица", 1998);
        Movie movie2 = new Movie("Аватар", 2009);
        Movie movie3 = new Movie("Властелин колец", 2001);

        store.addMovie(movie1);
        store.addMovie(movie2);
        store.addMovie(movie3);

        HttpRequest req = createGetRequest("/movies?year=true");

        HttpResponse<String> resp = sendRequest(req);

        assertEquals(400, resp.statusCode(), "Код ответа должен быть 400");

        ErrorResponse error = new Gson().fromJson(resp.body(), ErrorResponse.class);
        assertEquals("Неверное значение параметра year", error.getError());
        assertTrue(error.getDetails().contains(
                "Значение параметра year должно быть числом"
        ));
    }

    @DisplayName("Добавляет фильм при корректности данных")
    @Test
    void addMovieWithNormalParams() throws Exception {
        String json = "{\"title\":\"Матрица\",\"year\":1998}";
        HttpRequest req = createPostRequest(json, "application/json; charset=UTF-8");

        HttpResponse<String> resp = sendRequest(req);

        int responseCode = resp.statusCode();
        String responseBody = resp.body().trim();

        String answer = "{\"id\":1,\"title\":\"Матрица\",\"year\":1998}";
        assertEquals(201, responseCode, "Код ответа должен быть 201");
        assertEquals(answer, responseBody, "Тело ответа - добавленный фильм с полем id");
    }

    @DisplayName("Возвращает ошибку при пустом title")
    @Test
    void returnErrorWhenTitleIsEmpty() throws Exception {
        String json = "{\"title\":\"\",\"year\":1998}";
        HttpRequest req = createPostRequest(json, "application/json; charset=UTF-8");

        HttpResponse<String> resp = sendRequest(req);

        assertEquals(422, resp.statusCode(), "Код ответа должен быть 422");

        ErrorResponse error = new Gson().fromJson(resp.body(), ErrorResponse.class);
        assertEquals("Некорректное название фильма", error.getError());
        assertTrue(error.getDetails().contains(
                "Название не должно быть пустой строкой"
        ));
    }

    @DisplayName("Возвращает ошибку при слишком длинном title (> 100 символов)")
    @Test
    void returnErrorWhenTitlesLengthOver100Symbols() throws Exception {
        String word = "ha";
        String bigWord = word.repeat(50) + "h";

        String json = "{\"title\":\"" + bigWord + "\",\"year\":1998}";
        HttpRequest req = createPostRequest(json, "application/json; charset=UTF-8");

        HttpResponse<String> resp = sendRequest(req);

        assertEquals(422, resp.statusCode(), "Код ответа должен быть 422");

        ErrorResponse error = new Gson().fromJson(resp.body(), ErrorResponse.class);
        assertEquals("Некорректное название фильма", error.getError());
        assertTrue(error.getDetails().contains(
                "Название должно быть не более 100 символов"
        ));
    }

    @DisplayName("Добавляет фильм, когда длина его названия равно 100 символам")
    @Test
    void addMovieWhenTitlesLengthEquals100Symbols() throws Exception {
        String word = "ha";
        String bigWord = word.repeat(50);

        String json = "{\"title\":\"" + bigWord + "\",\"year\":1998}";
        HttpRequest req = createPostRequest(json, "application/json; charset=UTF-8");

        HttpResponse<String> resp = sendRequest(req);

        int responseCode = resp.statusCode();
        String responseBody = resp.body().trim();

        String answer = "{\"id\":1,\"title\":\"" + bigWord + "\",\"year\":1998}";
        assertEquals(201, responseCode, "Код ответа должен быть 201");
        assertEquals(answer, responseBody, "Тело ответа - добавленный фильм с полем id");
    }

    @DisplayName("Возвращает ошибку, когда year меньше 1888")
    @Test
    void returnErrorWhenYearIsLessThen1888() throws Exception {
        String json = "{\"title\":\"Матрица\",\"year\":1887}";
        HttpRequest req = createPostRequest(json, "application/json; charset=UTF-8");

        HttpResponse<String> resp = sendRequest(req);

        assertEquals(422, resp.statusCode(), "Код ответа должен быть 422");

        ErrorResponse error = new Gson().fromJson(resp.body(), ErrorResponse.class);
        assertEquals("Некорректный год фильма", error.getError());
        assertTrue(error.getDetails().contains(
                "Год должен принадлежать диапазону от 1888 до " + (CURRENT_YEAR + 1) + " года"
        ));
    }

    @DisplayName("Возвращает ошибку, когда year больше текущего года + 1")
    @Test
    void returnErrorWhenYearIsMoreThenCurrentYearPlusOne() throws Exception {
        String json = "{\"title\":\"Матрица\",\"year\":" + (CURRENT_YEAR + 2) + "}";
        HttpRequest req = createPostRequest(json, "application/json; charset=UTF-8");

        HttpResponse<String> resp = sendRequest(req);

        assertEquals(422, resp.statusCode(), "Код ответа должен быть 422");

        ErrorResponse error = new Gson().fromJson(resp.body(), ErrorResponse.class);
        assertEquals("Некорректный год фильма", error.getError());
        assertTrue(error.getDetails().contains(
                "Год должен принадлежать диапазону от 1888 до " + (CURRENT_YEAR + 1) + " года"
        ));
    }

    @DisplayName("Добавляет фильм, когда year равно 1888")
    @Test
    void addMovieWhenYearEquals1888() throws Exception {
        String json = "{\"title\":\"Матрица\",\"year\":1888}";
        HttpRequest req = createPostRequest(json, "application/json; charset=UTF-8");

        HttpResponse<String> resp = sendRequest(req);

        int responseCode = resp.statusCode();
        String responseBody = resp.body().trim();

        String answer = "{\"id\":1,\"title\":\"Матрица\",\"year\":1888}";
        assertEquals(201, responseCode, "Код ответа должен быть 201");
        assertEquals(answer, responseBody, "Тело ответа - добавленный фильм с полем id");
    }

    @DisplayName("Добавляет фильм, когда year равно текущему году + 1")
    @Test
    void addMovieWhenYearEqualsCurrentYearPlusOne() throws Exception {
        String json = "{\"title\":\"Матрица\",\"year\":" + (CURRENT_YEAR + 1) + "}";
        HttpRequest req = createPostRequest(json, "application/json; charset=UTF-8");

        HttpResponse<String> resp = sendRequest(req);

        int responseCode = resp.statusCode();
        String responseBody = resp.body().trim();

        String answer = "{\"id\":1,\"title\":\"Матрица\",\"year\":" + (CURRENT_YEAR + 1) + "}";
        assertEquals(201, responseCode, "Код ответа должен быть 201");
        assertEquals(answer, responseBody, "Тело ответа - добавленный фильм с полем id");
    }

    @DisplayName("Возвращает ошибку при неправильном Content-Type")
    @Test
    void returnErrorWhenContentTypeIsWrong() throws Exception {
        String json = "{\"title\":\"Матрица\",\"year\":1998}";
        HttpRequest req = createPostRequest(json, "application/jso; charset=UTF-8");

        HttpResponse<String> resp = sendRequest(req);

        assertEquals(415, resp.statusCode(), "Код ответа должен быть 415");

        ErrorResponse error = new Gson().fromJson(resp.body(), ErrorResponse.class);
        assertEquals("Неверный формат запроса", error.getError());
        assertTrue(error.getDetails().contains("Ожидается Content-Type application/json"));

    }

    @DisplayName("Возвращает ошибку при некорректном JSON")
    @Test
    void returnErrorWhenJSONIsNotValid() throws Exception {
        String json = "{\"title\":\"Матрица\", \"year\":1998";
        HttpRequest req = createPostRequest(json, "application/json; charset=UTF-8");

        HttpResponse<String> resp = sendRequest(req);

        assertEquals(400, resp.statusCode(), "Код ответа должен быть 400");

        ErrorResponse error = new Gson().fromJson(resp.body(), ErrorResponse.class);
        assertEquals("Неверный формат JSON", error.getError());
    }

    @DisplayName("Возвращает фильм по существующему id")
    @Test
    void returnMovieWhenIdExists() throws Exception {
        Movie movie1 = new Movie("Матрица", 1998);
        Movie movie2 = new Movie("Аватар", 2009);
        Movie movie3 = new Movie("Властелин колец", 2001);

        store.addMovie(movie1);
        store.addMovie(movie2);
        store.addMovie(movie3);

        HttpRequest req = createGetByIdRequest("2");

        HttpResponse<String> resp = sendRequest(req);

        String responseBody = resp.body().trim();

        String jsonString = "{\"id\":2,\"title\":\"Аватар\",\"year\":2009}";

        assertEquals(200, resp.statusCode(), "Код ответа должен быть 200");
        assertEquals(jsonString, responseBody, "Тело ответа - нужный фильм");
    }

    @DisplayName("Возвращает ошибку при получении, если фильм не найден")
    @Test
    void returnErrorWhenIdDoesNotExist() throws Exception {
        Movie movie1 = new Movie("Матрица", 1998);
        Movie movie2 = new Movie("Аватар", 2009);
        Movie movie3 = new Movie("Властелин колец", 2001);

        store.addMovie(movie1);
        store.addMovie(movie2);
        store.addMovie(movie3);

        HttpRequest req = createGetByIdRequest("4");

        HttpResponse<String> resp = sendRequest(req);

        assertEquals(404, resp.statusCode(), "Код ответа должен быть 404");

        ErrorResponse error = new Gson().fromJson(resp.body(), ErrorResponse.class);
        assertEquals("Фильм с таким id отсутствует", error.getError());
    }

    @DisplayName("Возвращает ошибку при получении, если id не число")
    @Test
    void returnErrorWhenIdIsNotANumber() throws Exception {
        Movie movie1 = new Movie("Матрица", 1998);
        Movie movie2 = new Movie("Аватар", 2009);
        Movie movie3 = new Movie("Властелин колец", 2001);

        store.addMovie(movie1);
        store.addMovie(movie2);
        store.addMovie(movie3);

        HttpRequest req = createGetByIdRequest("abc");

        HttpResponse<String> resp = sendRequest(req);

        assertEquals(400, resp.statusCode(), "Код ответа должен быть 400");

        ErrorResponse error = new Gson().fromJson(resp.body(), ErrorResponse.class);
        assertEquals("Неверное значение параметра id", error.getError());
        assertTrue(error.getDetails().contains("Значение параметра id должно быть числом"));
    }

    @DisplayName("Удаляет фильм по существующему id")
    @Test
    void deleteMovieWhenIdExists() throws Exception {
        Movie movie1 = new Movie("Матрица", 1998);
        Movie movie2 = new Movie("Аватар", 2009);
        Movie movie3 = new Movie("Властелин колец", 2001);

        store.addMovie(movie1);
        store.addMovie(movie2);
        store.addMovie(movie3);

        HttpRequest req = createDeleteByIdRequest("2");

        HttpResponse<String> resp = sendRequest(req);

        assertEquals(204, resp.statusCode(),
                "Код ответа должен быть 204");
        assertTrue(resp.body().isEmpty(),
                "Тело ответа должно быть пустым");

        assertTrue(store.getMovieById(2).isEmpty(),
                "Фильм должен быть удалён из хранилища");
    }

    @DisplayName("Возвращает ошибку при удалении, если фильм не найден")
    @Test
    void returnErrorWhileDeleteWhenIdDoesNotExist() throws Exception {
        Movie movie1 = new Movie("Матрица", 1998);
        Movie movie2 = new Movie("Аватар", 2009);
        Movie movie3 = new Movie("Властелин колец", 2001);

        store.addMovie(movie1);
        store.addMovie(movie2);
        store.addMovie(movie3);

        HttpRequest req = createDeleteByIdRequest("4");

        HttpResponse<String> resp = sendRequest(req);

        assertEquals(404, resp.statusCode(), "Код ответа должен быть 404");

        ErrorResponse error = new Gson().fromJson(resp.body(), ErrorResponse.class);
        assertEquals("Фильм с таким id отсутствует", error.getError());
    }

    @DisplayName("Возвращает ошибку при удалении, если id не число")
    @Test
    void returnErrorWhileDeleteWhenIdIsNotANumber() throws Exception {
        Movie movie1 = new Movie("Матрица", 1998);
        Movie movie2 = new Movie("Аватар", 2009);
        Movie movie3 = new Movie("Властелин колец", 2001);

        store.addMovie(movie1);
        store.addMovie(movie2);
        store.addMovie(movie3);

        HttpRequest req = createDeleteByIdRequest("abc");

        HttpResponse<String> resp = sendRequest(req);

        assertEquals(400, resp.statusCode(), "Код ответа должен быть 400");

        ErrorResponse error = new Gson().fromJson(resp.body(), ErrorResponse.class);
        assertEquals("Неверное значение параметра id", error.getError());
        assertTrue(error.getDetails().contains("Значение параметра id должно быть числом"));
    }
}