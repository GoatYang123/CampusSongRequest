package campus.melody.web;

import campus.melody.service.GpaCalculatorService;
import campus.melody.service.GpaCalculatorService.Assessment;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/gpa")
public class GpaController {
    private final GpaCalculatorService calculator;

    public GpaController(GpaCalculatorService calculator) {
        this.calculator = calculator;
    }

    @PostMapping("/calculate")
    public Map<String, Object> calculate(@RequestBody GpaRequest request) {
        if (request == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "请求内容不能为空 / Request body is required");
        }
        return ApiResponse.ok(calculator.calculate(request.subject(), request.target(), request.assessments()));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<Map<String, Object>> handleUnreadable() {
        return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", "分数或权重格式不正确，请只输入有效数字 / Invalid number or request format"));
    }

    public record GpaRequest(String subject, BigDecimal target, List<Assessment> assessments) {
    }
}
