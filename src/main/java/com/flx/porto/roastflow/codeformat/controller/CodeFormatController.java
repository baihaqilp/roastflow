package com.flx.porto.roastflow.codeformat.controller;

import com.flx.porto.roastflow.codeformat.common.CodeType;
import com.flx.porto.roastflow.codeformat.model.dto.CodeFormatPreviewResponse;
import com.flx.porto.roastflow.codeformat.model.dto.CodeFormatResponse;
import com.flx.porto.roastflow.codeformat.model.dto.UpdateCodeFormatRequest;
import com.flx.porto.roastflow.codeformat.service.CodeFormatService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/code-formats")
public class CodeFormatController {

    private final CodeFormatService codeFormatService;

    public CodeFormatController(CodeFormatService codeFormatService) {
        this.codeFormatService = codeFormatService;
    }

    @GetMapping
    public List<CodeFormatResponse> findAll() {
        return codeFormatService.findAll();
    }

    @PutMapping("/{type}")
    public CodeFormatResponse update(@PathVariable CodeType type, @Valid @RequestBody UpdateCodeFormatRequest request) {
        return codeFormatService.update(type, request.pattern());
    }

    @PostMapping("/{type}/preview")
    public CodeFormatPreviewResponse preview(@PathVariable CodeType type, @Valid @RequestBody UpdateCodeFormatRequest request) {
        return codeFormatService.preview(type, request.pattern());
    }
}
