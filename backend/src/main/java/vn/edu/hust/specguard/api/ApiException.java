package vn.edu.hust.specguard.api;
public final class ApiException extends RuntimeException {
    public final int status;
    public final String code;
    public ApiException(int status,String code,String detail){
        super(detail);
        this.status=status;
        this.code=code;
    }
    public static ApiException invalid(String s){
        return new ApiException(422,"VALIDATION_ERROR",s);
    }
    public static ApiException conflict(String s){
        return new ApiException(409,"STATE_CONFLICT",s);
    }
    public static ApiException missing(){
        return new ApiException(404,"RESOURCE_NOT_FOUND","Resource not found");
    }
    public static ApiException denied(){
        return new ApiException(403,"FORBIDDEN","Access denied");
    }
    public static ApiException unauthorized(){
        return new ApiException(401,"UNAUTHENTICATED","Invalid credentials or token");
    }
    public static ApiException unavailable(String s){
        return new ApiException(503,"SERVICE_UNAVAILABLE",s);
    }
}
