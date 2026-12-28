package site.govana.vyzedesk.web;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@ControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ResourceNotFoundException.class)
    public String handleNotFound(ResourceNotFoundException ex, HttpServletResponse response, Model model) {
        response.setStatus(HttpStatus.NOT_FOUND.value());
        model.addAttribute("statusCode", 404);
        model.addAttribute("errorTitle", "Запись не найдена");
        model.addAttribute("errorMessage", ex.getMessage() != null ? ex.getMessage() : "Запрошенный ресурс не существует.");
        return "error";
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public String handleBadRequest(MethodArgumentTypeMismatchException ex, HttpServletResponse response, Model model) {
        response.setStatus(HttpStatus.BAD_REQUEST.value());
        model.addAttribute("statusCode", 400);
        model.addAttribute("errorTitle", "Некорректный запрос");
        model.addAttribute("errorMessage", "Передан неверный формат параметра запроса.");
        return "error";
    }
}
