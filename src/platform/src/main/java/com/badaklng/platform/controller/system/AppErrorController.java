package com.badaklng.platform.controller.system;

import com.badaklng.platform.dto.DataTableResponse;
import com.badaklng.platform.entity.system.AppError;
import com.badaklng.platform.model.system.AppErrorForm;
import com.badaklng.platform.security.PageAccessGuard;
import com.badaklng.platform.service.system.AppErrorService;
import com.badaklng.platform.service.system.AppLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.text.SimpleDateFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/admin/error")
@RequiredArgsConstructor
public class AppErrorController {

    private final AppErrorService errorService;
    private final AppLogService logService;
    private final PageAccessGuard pageAccessGuard;

    @GetMapping
    public String list(Model model) {
        model.addAttribute("pageTitle", pageAccessGuard.require(AppErrorForm.LIST_URL));
        return "admin/error/list";
    }

    @PostMapping("/data")
    @ResponseBody
    public DataTableResponse<Map<String, Object>> data(@ModelAttribute AppErrorForm form) {
        try {
            int pageSize = Math.max(form.getLength(), 1);
            int pageNum  = form.getStart() / pageSize;

            PageRequest pageable = PageRequest.of(pageNum, pageSize, Sort.by("errorTime").descending());
            Page<AppError> page = errorService.findFiltered(form, pageable);

            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy HH:mm:ss");
            List<Map<String, Object>> rows = page.getContent().stream().map(err -> {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("errorId",    err.getErrorId());
                row.put("errorType",  err.getErrorType());
                row.put("errorLog",   err.getErrorLog());
                row.put("errorUrl",   err.getErrorUrl());
                row.put("errorIp",    err.getErrorIp());
                row.put("addedBy",    err.getAddedBy());
                row.put("errorTime",  err.getErrorTime() != null ? sdf.format(err.getErrorTime()) : "");
                row.put("isSolved",   err.getIsSolved());
                row.put("solvedBy",   err.getSolvedBy());
                row.put("solvedNote", err.getSolvedNote());
                row.put("solvedTime", err.getSolvedTime() != null ? sdf.format(err.getSolvedTime()) : "");
                return row;
            }).collect(Collectors.toList());

            return new DataTableResponse<>(
                    form.getDraw(),
                    errorService.countTotal(),
                    page.getTotalElements(),
                    rows);

        } catch (Exception e) {
            return DataTableResponse.error(form.getDraw(), e.getMessage());
        }
    }

    @PostMapping("/{id}/solve")
    public String solve(@PathVariable String id,
                        @RequestParam(value = "note", required = false) String note,
                        RedirectAttributes ra) {
        pageAccessGuard.require(AppErrorForm.LIST_URL);
        errorService.markSolved(id, note);
        logService.log("SOLVE", "AppError", "Marked error " + id + " as solved");
        ra.addFlashAttribute("successMsg", "Error marked as solved.");
        return "redirect:/admin/error";
    }

    @PostMapping("/{id}/reopen")
    public String reopen(@PathVariable String id, RedirectAttributes ra) {
        pageAccessGuard.require(AppErrorForm.LIST_URL);
        errorService.reopen(id);
        logService.log("REOPEN", "AppError", "Reopened error " + id);
        ra.addFlashAttribute("successMsg", "Error reopened.");
        return "redirect:/admin/error";
    }
}
