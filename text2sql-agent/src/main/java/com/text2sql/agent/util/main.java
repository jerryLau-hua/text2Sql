package com.text2sql.agent.util;

/**
 * @program: text2sql
 * @description: 测试
 * @author: JerryLau
 * @create: 2026-06-15 09:43
 **/
public class main {
    public static void main(String[] args) {

        String encode = PasswordUtil.encode("cc");
        System.out.println(encode);

//        boolean matches = PasswordUtil.matches("admin123", "b5NgLYVuCdu3P5zuQCJ7r0v6/Ma+09fQJSDVRbe/y42neFqHsHuy1xmreDyBsRlj");
//        System.out.println(matches);

    }
}
