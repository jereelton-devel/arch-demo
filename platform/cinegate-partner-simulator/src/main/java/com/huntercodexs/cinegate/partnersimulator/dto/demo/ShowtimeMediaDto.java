package com.huntercodexs.cinegate.partnersimulator.dto.demo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.validation.constraints.Size;

@Getter
@Setter
@NoArgsConstructor
@Schema(name = "Showtime Media", description = "Poster and banner of a showtime (spec 036); null or blank = none")
public class ShowtimeMediaDto {

    @Schema(example = "http://localhost:4300/media/posters/o-ultimo-algoritmo.png")
    @Size(max = 500)
    private String posterUrl;

    @Schema(description = "Image, GIF or MP4/WebM video", example = "http://localhost:4300/media/banners/o-ultimo-algoritmo.mp4")
    @Size(max = 500)
    private String bannerUrl;
}
