package com.badaklng.platform.dto;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class MenuDto {
    private Long menuId;
    private String menuName;
    private String menuUrl;
    private String menuIcon;
    private Integer menuOrder;
    private List<MenuDto> children = new ArrayList<>();
}
