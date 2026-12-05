package com.huntercodexs.cinegate.rules.dto;

import lombok.*;

@Getter
@Setter
@ToString
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class RulesResponseDto {
    public Boolean status;
    public String message;
}
