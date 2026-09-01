package com.badaklng.platform.controller.system;

import com.badaklng.platform.dto.DataTableResponse;
import com.badaklng.platform.entity.system.AppLog;
import com.badaklng.platform.model.system.AppLogForm;
import com.badaklng.platform.security.PageAccessGuard;
import com.badaklng.platform.service.system.AppLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import java.text.SimpleDateFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/admin/log")
@RequiredArgsConstructor
public class AppLogController {

    private final AppLogService logService;
    private final PageAccessGuard pageAccessGuard;

    @GetMapping
    public String list(Model model) {
        model.addAttribute("pageTitle", pageAccessGuard.require(AppLogForm.LIST_URL));
        return "admin/log/list";
    }

    @PostMapping("/data")
    @ResponseBody
    public DataTableResponse<Map<String, Object>> data(@ModelAttribute AppLogForm form) {
        try {
            int pageSize = Math.max(form.getLength(), 1);
            int pageNum  = form.getStart() / pageSize;

            PageRequest pageable = PageRequest.of(pageNum, pageSize, Sort.by("addedDate").descending());
            Page<AppLog> page    = logService.findFiltered(form, pageable);

            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy HH:mm");
            List<Map<String, Object>> rows = page.getContent().stream().map(log -> {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("logAction", log.getLogAction());
                row.put("logModule", log.getLogModule());
                row.put("logDetail", log.getLogDetail());
                row.put("logIp",     log.getLogIp());
                row.put("addedBy",   log.getAddedBy());
                row.put("addedDate", log.getAddedDate() != null ? sdf.format(log.getAddedDate()) : "");
                return row;
            }).collect(Collectors.toList());

            return new DataTableResponse<>(
                    form.getDraw(),
                    logService.countTotal(),
                    page.getTotalElements(),
                    rows);

        } catch (Exception e) {
            return DataTableResponse.error(form.getDraw(), e.getMessage());
        }
    }
}
