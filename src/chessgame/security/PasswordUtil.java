package chessgame.security;

import org.mindrot.jbcrypt.BCrypt;

// Class tiện ích mã hóa và xác thực mật khẩu sử dụng BCrypt
public class PasswordUtil {
    
    /**
     * Hashes a password using BCrypt
     * @param password the plain text password to hash
     * @return the hashed password
     */
    public static String hashPassword(String password) {
        return BCrypt.hashpw(password, BCrypt.gensalt());
    }
    
    /**
     * Verifies a password against a hashed password
     * @param password the plain text password
     * @param hashedPassword the hashed password to compare against
     * @return true if the password matches, false otherwise
     */
    public static boolean verifyPassword(String password, String hashedPassword) {
        try {
            return BCrypt.checkpw(password, hashedPassword);
        } catch (Exception e) {
            return false;
        }
    }
}