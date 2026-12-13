package ru.practicum.moviehub.store;

import ru.practicum.moviehub.model.Movie;

import java.util.*;


public class MoviesStore {
    private final Map<Long, Movie> movies = new HashMap<>();
    private long nextId = 1;

    public Movie addMovie(Movie movie) {
        movie.setId(nextId);
        movies.put(nextId, movie);
        nextId++;
        return movie;
    }

    public List<Movie> getAllMovies() {
        return new ArrayList<>(movies.values());
    }

    public boolean deleteMovieById(long id) {
        return movies.remove(id) != null;
    }

    public Optional<Movie> getMovieById(long id) {
        return Optional.ofNullable(movies.get(id));
    }

    public List<Movie> getMoviesByYear(int year) {
        List<Movie> result = new ArrayList<>();
        for (Movie movie : movies.values()) {
            if (movie.getYear() == year) {
                result.add(movie);
            }
        }
        return result;
    }

    public void clear() {
        movies.clear();
        nextId = 1;
    }
}