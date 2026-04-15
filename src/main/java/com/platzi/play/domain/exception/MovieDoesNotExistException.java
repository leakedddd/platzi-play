package com.platzi.play.domain.exception;

public class MovieDoesNotExistException extends RuntimeException{
    public MovieDoesNotExistException(Long id) {
        super("La pelicula con el ID: " + id + " no existe.");
    }
}
