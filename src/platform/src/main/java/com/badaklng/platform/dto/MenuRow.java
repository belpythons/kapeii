package com.badaklng.platform.dto;

import com.badaklng.platform.entity.system.AppMenu;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class MenuRow {
    private final AppMenu menu;
    private final int depth;
}
