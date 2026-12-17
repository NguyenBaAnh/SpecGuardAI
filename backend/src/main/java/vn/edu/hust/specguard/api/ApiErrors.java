package vn.edu.hust.specguard.api;
import java.util.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
@RestControllerAdvice
public class ApiErrors {
    public static Map<String,Object> body(int status,String code,String detail){
        return Map.of("type","about:blank","title",HttpStatus.valueOf(status).getReasonPhrase(),"status",status,"code",code,"detail",detail,"traceId",UUID.randomUUID().toString());
    }
    public static ResponseEntity<Object> response(int s,String c,String d){
        return ResponseEntity.status(s).contentType(MediaType.APPLICATION_PROBLEM_JSON).body(body(s,c,d));
    }
    @ExceptionHandler(ApiException.class) public ResponseEntity<Object> api(ApiException e){
        return response(e.status,e.code,e.getMessage());
    }
    @ExceptionHandler({
        DataIntegrityViolationException.class,TransactionSystemException.class
    }
    ) public ResponseEntity<Object> constraint(Exception e){
        return response(409,"STATE_CONFLICT","Database constraint rejected the operation");
    }
    @ExceptionHandler({
        HttpMessageNotReadableException.class,IllegalArgumentException.class
    }
    ) public ResponseEntity<Object> malformed(Exception e){
        return response(400,"INVALID_REQUEST","Invalid request format");
    }
    @ExceptionHandler(MaxUploadSizeExceededException.class) public ResponseEntity<Object> large(Exception e){
        return response(413,"PAYLOAD_TOO_LARGE","File exceeds size limit");
    }
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class) public ResponseEntity<Object> media(Exception e){
        return response(415,"UNSUPPORTED_MEDIA_TYPE","Unsupported media type");
    }
    @ExceptionHandler(org.springframework.web.servlet.resource.NoResourceFoundException.class) public ResponseEntity<Object> unknown(Exception e){
        return response(404,"RESOURCE_NOT_FOUND","Resource not found");
    }
    @ExceptionHandler(org.springframework.web.bind.MissingServletRequestParameterException.class) public ResponseEntity<Object> missingParam(Exception e){
        return response(400,"INVALID_REQUEST","Required parameter missing");
    }
    @ExceptionHandler(Exception.class) public ResponseEntity<Object> unexpected(Exception e){
        return response(500,"INTERNAL_ERROR","Unexpected server error");
    }
}
