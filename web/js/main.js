// Quản lý logic xác thực người dùng bao gồm đăng ký và đăng nhập
const API = "http://localhost:8080/api";

// Xử lý đăng ký người dùng mới
async function register() {
    // Get form values
    const username = document.getElementById("username").value;
    const password = document.getElementById("password").value;
    
    // Validate input
    if (!username || !password) {
        alert("Vui lòng nhập đầy đủ tên đăng nhập và mật khẩu!");
        return;
    }
    
    // Show loading state
    const registerBtn = event.target;
    const originalText = registerBtn.innerHTML;
    registerBtn.innerHTML = '<i class="fas fa-spinner fa-spin"></i> Đang đăng ký...';
    registerBtn.disabled = true;
    
    try {
        // Gửi yêu cầu POST đến endpoint đăng ký
        const res = await fetch(`${API}/users/register`, {
            // Phương thức HTTP là POST
            method: "POST",
            // Đặt header để chỉ định loại nội dung là JSON
            headers: {"Content-Type": "application/json"},
            // Gửi dữ liệu đăng ký dưới dạng JSON
            body: JSON.stringify({
                // Lấy giá trị username từ input field
                username: username,
                // Lấy giá trị password từ input field
                password: password
            })
        });
        
        // Hiển thị thông báo kết quả đăng ký
        if (res.ok) {
            alert("Đăng ký thành công! Vui lòng đăng nhập.");
            // Clear form
            document.getElementById("username").value = "";
            document.getElementById("password").value = "";
        } else {
            const errorData = await res.json();
            alert(`Lỗi đăng ký: ${errorData.message || "Vui lòng thử lại sau."}`);
        }
    } catch (error) {
        console.error("Lỗi khi đăng ký:", error);
        alert("Lỗi kết nối. Vui lòng kiểm tra lại kết nối mạng.");
    } finally {
        // Restore button state
        registerBtn.innerHTML = originalText;
        registerBtn.disabled = false;
    }
}

// Xử lý đăng nhập người dùng
async function login() {
    // Get form values
    const username = document.getElementById("username").value;
    const password = document.getElementById("password").value;
    
    // Validate input
    if (!username || !password) {
        alert("Vui lòng nhập đầy đủ tên đăng nhập và mật khẩu!");
        return;
    }
    
    // Show loading state
    const loginBtn = event.target;
    const originalText = loginBtn.innerHTML;
    loginBtn.innerHTML = '<i class="fas fa-spinner fa-spin"></i> Đang đăng nhập...';
    loginBtn.disabled = true;
    
    try {
        // Gửi yêu cầu POST đến endpoint đăng nhập
        const res = await fetch(`${API}/users/login`, {
            // Phương thức HTTP là POST
            method: "POST",
            // Đặt header để chỉ định loại nội dung là JSON
            headers: {"Content-Type": "application/json"},
            // Gửi dữ liệu đăng nhập dưới dạng JSON
            body: JSON.stringify({
                // Lấy giá trị username từ input field
                username: username,
                // Lấy giá trị password từ input field
                password: password
            })
        });
        
        // Kiểm tra nếu yêu cầu thành công
        if (res.ok) {
            // Phân tích JSON response
            const data = await res.json();
            // Lưu token vào localStorage để xác thực các yêu cầu tiếp theo
            localStorage.setItem("token", data.token);
            // Lưu thông tin người dùng vào localStorage
            localStorage.setItem("user", JSON.stringify(data));
            // Chuyển hướng đến trang lobby
            location.href = "lobby.html";
        } else {
            const errorData = await res.json();
            alert(`Lỗi đăng nhập: ${errorData.message || "Sai tên đăng nhập hoặc mật khẩu."}`);
        }
    } catch (error) {
        console.error("Lỗi khi đăng nhập:", error);
        alert("Lỗi kết nối. Vui lòng kiểm tra lại kết nối mạng.");
    } finally {
        // Restore button state
        loginBtn.innerHTML = originalText;
        loginBtn.disabled = false;
    }
}

// Add animation to form elements when page loads
document.addEventListener('DOMContentLoaded', function() {
    const authCard = document.querySelector('.auth-card');
    if (authCard) {
        authCard.classList.add('animate__animated', 'animate__fadeInUp');
    }
    
    // Add focus effects to inputs
    const inputs = document.querySelectorAll('input');
    inputs.forEach(input => {
        input.addEventListener('focus', function() {
            this.parentElement.classList.add('focused');
        });
        
        input.addEventListener('blur', function() {
            this.parentElement.classList.remove('focused');
        });
    });
});