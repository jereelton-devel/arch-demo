package com.huntercodexs.cinegate.rules.controller;

import com.huntercodexs.cinegate.rules.dto.RulesRequestDto;
import com.huntercodexs.cinegate.rules.dto.RulesResponseDto;
import com.huntercodexs.cinegate.rules.service.RulesService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RefreshScope
@RestController
@CrossOrigin(origins = "*")
@RequestMapping("${api.prefix}")
public class RulesController {

	@Autowired
	RulesService rulesService;
	
	@PostMapping(path = "/check-rules")
	@ResponseBody
	public RulesResponseDto checkRules(@RequestBody RulesRequestDto rulesRequestDto) {
		return rulesService.checkRules(rulesRequestDto);
	}
	
}
