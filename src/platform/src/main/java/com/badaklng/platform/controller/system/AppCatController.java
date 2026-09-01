package com.badaklng.platform.controller.system;

import com.badaklng.platform.model.system.AppCatForm;
import com.badaklng.platform.security.PageAccessGuard;
import com.badaklng.platform.service.system.AppCatService;
import com.badaklng.platform.service.system.AppLogService;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/cat")
@RequiredArgsConstructor
public class AppCatController {

    private final AppCatService catService;
    private final AppLogService logService;
    private final PageAccessGuard pageAccessGuard;

    @GetMapping
    public String list(Model model) {
        model.addAttribute("pageTitle", pageAccessGuard.require(AppCatForm.LIST_URL));
        model.addAttribute("cats", catService.findAll());
        return "admin/cat/list";
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("pageTitle", pageAccessGuard.require(AppCatForm.FORM_URL));
        model.addAttribute("cat", new AppCatForm());
        return "admin/cat/form";
    }

    @GetMapping("/{type}/{value}/edit")
    public String editForm(@PathVariable String type, @PathVariable String value, Model model) {
        model.addAttribute("pageTitle", pageAccessGuard.require(AppCatForm.FORM_URL));
        model.addAttribute("cat", AppCatForm.from(catService.findById(type, value)));
        return "admin/cat/form";
    }

    @PostMapping("/save")
    public String save(@ModelAttribute AppCatForm form, RedirectAttributes ra) {
        pageAccessGuard.requireAction(AppCatForm.FORM_URL, "SUBMIT");
        catService.save(form.toEntity());
        logService.log("SAVE", "AppCat", "Saved catalog: " + form.getCatType() + "/" + form.getCatValue());
        ra.addFlashAttribute("successMsg", "Catalog entry saved successfully.");
        return "redirect:/admin/cat";
    }

    @PostMapping("/{type}/{value}/delete")
    public String delete(@PathVariable String type, @PathVariable String value, RedirectAttributes ra) {
        pageAccessGuard.requireAction(AppCatForm.LIST_URL, "DELETE");
        catService.delete(type, value);
        logService.log("DELETE", "AppCat", "Deleted catalog: " + type + "/" + value);
        ra.addFlashAttribute("successMsg", "Catalog entry deleted.");
        return "redirect:/admin/cat";
    }
}
