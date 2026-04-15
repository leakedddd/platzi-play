package com.platzi.play.persistence.crud;

import com.platzi.play.persistence.entity.MovieEntity;
import org.springframework.data.repository.CrudRepository;

import java.util.List;

//Interfaz que habla directamente con la BD, hereda todos los metodos de CrudRepository (JPA)
public interface CrudMovieEntity extends CrudRepository<MovieEntity, Long> {

    List<MovieEntity> id(Long id);
    MovieEntity findFirstByTitle(String title);
}
