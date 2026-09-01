package com.badaklng.platform.controller.system;

import com.badaklng.platform.entity.system.AppJob;
import com.badaklng.platform.model.system.AppJobForm;
import com.badaklng.platform.security.PageAccessGuard;
import com.badaklng.platform.service.system.AppJobService;
import com.badaklng.platform.service.system.AppLogService;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/job")
@RequiredArgsConstructor
public class AppJobController {

    private final AppJobService jobService;
    private final AppLogService logService;
    private final PageAccessGuard pageAccessGuard;

    @GetMapping
    public String list(Model model) {
        model.addAttribute("pageTitle", pageAccessGuard.require(AppJobForm.LIST_URL));
        model.addAttribute("jobs", jobService.findAll());
        return "admin/job/list";
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("pageTitle", pageAccessGuard.require(AppJobForm.FORM_URL));
        model.addAttribute("job", new AppJobForm());
        return "admin/job/form";
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        model.addAttribute("pageTitle", pageAccessGuard.require(AppJobForm.FORM_URL));
        model.addAttribute("job", AppJobForm.from(jobService.findById(id)));
        return "admin/job/form";
    }

    @PostMapping("/save")
    public String save(@ModelAttribute("job") AppJobForm form, RedirectAttributes ra) {
        pageAccessGuard.require(AppJobForm.FORM_URL);
        AppJob saved = jobService.save(form.toEntity());
        logService.log("SAVE", "AppJob", "Saved job: " + saved.getJobId() + " - " + saved.getJobDesc());
        ra.addFlashAttribute("successMsg", "Job saved successfully.");
        return "redirect:/admin/job";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes ra) {
        pageAccessGuard.require(AppJobForm.FORM_URL);
        jobService.delete(id);
        logService.log("DELETE", "AppJob", "Deleted job id: " + id);
        ra.addFlashAttribute("successMsg", "Job deleted.");
        return "redirect:/admin/job";
    }
}
