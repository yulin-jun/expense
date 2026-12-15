package com.expense.utils;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import java.security.MessageDigest;

public class MD5Util {

	private static final Log log = LogFactory.getLog(MD5Util.class);

	/***
	 * MD5加码生成32位md5码
	 */
	public static String getMD5String(String inStr) {
		MessageDigest md5 = null;
		try {
			md5 = MessageDigest.getInstance("MD5");
		} catch (Exception e) {
			log.error("MD5 摘要算法不可用", e);
			return "";
		}
		char[] charArray = inStr.toCharArray();
		byte[] byteArray = new byte[charArray.length];
		for (int i = 0; i < charArray.length; i++)
			byteArray[i] = (byte) charArray[i];
		byte[] md5Bytes = md5.digest(byteArray);
		StringBuffer hexValue = new StringBuffer();
		for (int i = 0; i < md5Bytes.length; i++) {
			int val = ((int) md5Bytes[i]) & 0xff;
			if (val < 16)
				hexValue.append("0");
			hexValue.append(Integer.toHexString(val));
		}
		return hexValue.toString();
	}
	/***
	 * 自己规则加密
	 * @param inStr
	 * @return
	 */
	public static String MD5(String inStr){
		String xy = "abc";
		String finalStr="";
		if(inStr!=null){
			String fStr = inStr.substring(0, 1);
			String lStr = inStr.substring(1, inStr.length());
			finalStr = getMD5String( fStr+xy+lStr);
		}else{
			finalStr = getMD5String(xy);
		}
		return finalStr;  
	}
}
