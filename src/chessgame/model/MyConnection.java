/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package chessgame.model;

import java.sql.Connection;
import javax.swing.JOptionPane;
import java.sql.DriverManager;

/**
 *
 * @author TDat
 */
public class MyConnection {
    public Connection getConnection() {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
            String URL = "jdbc:mysql://localhost:3306/chessgame?useSSL=false&serverTimezone=UTC";
            Connection con = DriverManager.getConnection(URL, "root", "");
            return con;
        } 
        catch (Exception ex) {
            JOptionPane.showMessageDialog(null, ex.toString(),"loi",JOptionPane.ERROR_MESSAGE);
            return null;
        }
    }
}
