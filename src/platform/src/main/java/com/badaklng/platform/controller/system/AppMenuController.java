package com.badaklng.platform.controller.system;

import com.badaklng.platform.entity.system.AppMenu;
import com.badaklng.platform.entity.system.AppPage;
import com.badaklng.platform.model.system.AppMenuForm;
import com.badaklng.platform.security.PageAccessGuard;
import com.badaklng.platform.service.system.AppLogService;
import com.badaklng.platform.service.system.AppMenuService;
import com.badaklng.platform.service.system.AppPageService;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/menu")
@RequiredArgsConstructor
public class AppMenuController {

    private final AppMenuService menuService;
    private final AppPageService pageService;
    private final AppLogService logService;
    private final PageAccessGuard pageAccessGuard;

    @GetMapping
    public String list(Model model) {
        model.addAttribute("pageTitle", pageAccessGuard.require(AppMenuForm.LIST_URL));
        model.addAttribute("rows", menuService.findAllInHierarchy());
        return "admin/menu/list";
    }

    @PostMapping("/{id}/move")
    public String move(@PathVariable Long id,
                       @RequestParam("direction") String direction,
                       Model model) {
        pageAccessGuard.require(AppMenuForm.LIST_URL);
        boolean moved = menuService.move(id, direction);
        if (moved) {
            logService.log("MOVE", "AppMenu", "Moved menu id " + id + " " + direction);
        }
        model.addAttribute("rows", menuService.findAllInHierarchy());
        return "admin/menu/list :: rows";
    }

    @GetMapping("/icon-picker")
    public String iconPicker() {
        pageAccessGuard.require(AppMenuForm.FORM_URL);
        return "admin/menu/icon-picker";
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("pageTitle", pageAccessGuard.require(AppMenuForm.FORM_URL));
        model.addAttribute("menu", new AppMenuForm());
        model.addAttribute("allMenus", menuService.findAll());
        model.addAttribute("allPages", activePages());
        return "admin/menu/form";
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        model.addAttribute("pageTitle", pageAccessGuard.require(AppMenuForm.FORM_URL));
        model.addAttribute("menu", AppMenuForm.from(menuService.findById(id)));
        model.addAttribute("allMenus", menuService.findAll());
        model.addAttribute("allPages", activePages());
        return "admin/menu/form";
    }

    @PostMapping("/save")
    public String save(@ModelAttribute("menu") AppMenuForm form, RedirectAttributes ra) {
        pageAccessGuard.requireAction(AppMenuForm.FORM_URL, "SUBMIT");
        AppMenu menu = form.toEntity();
        if (form.getParentMenuId() != null) {
            menu.setParent(menuService.findById(form.getParentMenuId()));
        }
        if (form.getPageId() != null) {
            menu.setPage(pageService.findById(form.getPageId()));
        }
        menuService.save(menu);
        logService.log("SAVE", "AppMenu", "Saved menu: " + form.getMenuName());
        ra.addFlashAttribute("successMsg", "Menu saved successfully.");
        return "redirect:/admin/menu";
    }

    private List<AppPage> activePages() {
        return pageService.findAll().stream()
                .filter(p -> "Y".equalsIgnoreCase(p.getActiveFlag()))
                .sorted(Comparator.comparing(AppPage::getPageName,
                        Comparator.nullsLast(String::compareToIgnoreCase)))
                .collect(Collectors.toList());
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes ra) {
        pageAccessGuard.requireAction(AppMenuForm.LIST_URL, "DELETE");
        menuService.delete(id);
        logService.log("DELETE", "AppMenu", "Deactivated menu id: " + id);
        ra.addFlashAttribute("successMsg", "Menu deactivated.");
        return "redirect:/admin/menu";
    }
}
