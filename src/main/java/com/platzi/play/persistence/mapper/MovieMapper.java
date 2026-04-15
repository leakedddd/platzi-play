package com.platzi.play.persistence.mapper;

import com.platzi.play.domain.dto.MovieDto;
import com.platzi.play.domain.dto.UpdateMovieDto;
import com.platzi.play.persistence.entity.MovieEntity;
import org.mapstruct.InheritInverseConfiguration;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

import java.util.List;

//Mappeador que asigna los atributos del entity a los atributos del Dto
//También declara los métodos donde se hace la conversion
@Mapper(componentModel = "spring", uses = {GenreMapper.class, StateMapper.class})
public interface MovieMapper {
    @Mapping(source = "length", target = "duration")
    @Mapping(source = "gender", target = "genre", qualifiedByName = "stringToGenre")
    @Mapping(source = "clasification", target = "rating")
    @Mapping(source = "state", target = "state", qualifiedByName = "stringToBoolean")
    MovieDto toDto(MovieEntity entity);
    List<MovieDto> toDto(Iterable<MovieEntity> entities);

    @InheritInverseConfiguration
    @Mapping(source = "genre", target = "gender", qualifiedByName = "genreToString")
    @Mapping(source = "state", target = "state", qualifiedByName = "booleanToString")
    MovieEntity toEntity(MovieDto dto);

    @Mapping(source = "rating", target = "clasification")
    @Mapping(source = "state", target = "state", qualifiedByName = "booleanToString")
    void updateEntityFromDto(UpdateMovieDto updateMovieDto, @MappingTarget MovieEntity entity);
}
