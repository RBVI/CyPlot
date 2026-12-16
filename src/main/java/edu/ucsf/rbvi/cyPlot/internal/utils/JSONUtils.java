package edu.ucsf.rbvi.cyPlot.internal.utils;

import java.io.IOException;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.StringJoiner;

import org.json.simple.JSONArray;
import org.json.simple.JSONObject;
import org.json.simple.parser.ContainerFactory;
import org.json.simple.parser.JSONParser;
import org.json.simple.parser.ParseException;

public class JSONUtils {
	static ContainerFactory factory = new MyContainerFactory();

	/**
	 * Escape a string so that it can be safely placed inside a quoted Javascript string
	 * that is itself inside an HTML script element.
	 *
	 * @param str the string to escape
	 * @return the escaped string, without any surrounding quotes
	 */
	public static String escapeJS(String str) {
		if (str == null) return "null";
		StringBuilder builder = new StringBuilder(str.length()+8);
		for (int i = 0; i < str.length(); i++) {
			char c = str.charAt(i);
			switch (c) {
				case '\\': builder.append("\\\\"); break;
				case '\'': builder.append("\\'"); break;
				case '"': builder.append("\\\""); break;
				case '\n': builder.append("\\n"); break;
				case '\r': builder.append("\\r"); break;
				case '<': builder.append("\\x3C"); break; // Don't let data close our script element
				case 0x2028: builder.append("\\").append("u2028"); break;
				case 0x2029: builder.append("\\").append("u2029"); break;
				default: builder.append(c);
			}
		}
		return builder.toString();
	}

	/**
	 * Convert a single value to a quoted Javascript string, or null if there is no value.
	 */
	public static String toJSValue(Object value) {
		if (value == null) return "null";
		return "'"+escapeJS(value.toString())+"'";
	}

	/**
	 * Convert a list of values to a Javascript array of quoted strings. Missing values
	 * are written as null, which plotly treats as a gap.
	 */
	public static String toJSArray(Iterable<?> values) {
		StringJoiner joiner = new StringJoiner(",", "[", "]");
		for (Object value: values)
			joiner.add(toJSValue(value));
		return joiner.toString();
	}

	/**
	 * Determine where to plot p-values of 0, which have no finite -log10. These are the
	 * most significant points, so we place them one log unit above the smallest
	 * non-zero p-value rather than dropping them.
	 */
	public static double getNegLogCeiling(Iterable<?> pValues) {
		double min = Double.POSITIVE_INFINITY;
		for (Object value: pValues) {
			double v = toDouble(value);
			if (v > 0.0 && v < min)
				min = v;
		}
		if (Double.isInfinite(min))
			return -Math.log10(Double.MIN_NORMAL);
		return -Math.log10(min) + 1.0;
	}

	/**
	 * Convert a list of p-values to a Javascript array of -log10 values. Missing,
	 * non-numeric and negative values are written as null.
	 *
	 * @param pValues the p-values
	 * @param ceiling the value to use for p-values of 0
	 */
	public static String toNegLogJSArray(Iterable<?> pValues, double ceiling) {
		List<Double> converted = new ArrayList<>();
		for (Object value: pValues) {
			double v = toDouble(value);
			if (v == 0.0)
				converted.add(ceiling);
			else if (v > 0.0 && !Double.isInfinite(v))
				converted.add(-Math.log10(v));
			else
				converted.add(null);
		}
		return toJSArray(converted);
	}

	private static double toDouble(Object value) {
		if (value instanceof Number)
			return ((Number)value).doubleValue();
		if (value == null)
			return Double.NaN;
		try {
			return Double.parseDouble(value.toString());
		} catch (NumberFormatException nfe) {
			return Double.NaN;
		}
	}

	public static Map<String, String> getMap(String data) throws ParseException {
		JSONParser parser = new JSONParser();
		Map<String, Object> obj = (Map)parser.parse(data, factory);
		Map<String, String> returnMap = new LinkedHashMap<>();
		for (Object key: obj.keySet()) {
			String strKey = key.toString();
			returnMap.put(strKey, arrayToString(obj.get(key)));
		}
		return returnMap;
	}

	public static Map<String, String> getMapNegLog(String data) throws ParseException {
		JSONParser parser = new JSONParser();
		Map<String, Object> obj = (Map)parser.parse(data, factory);

		// All of the traces share an axis, so they need to share a ceiling
		List<Object> allValues = new ArrayList<>();
		for (Object value: obj.values()) {
			if (value instanceof JSONArray)
				allValues.addAll((JSONArray)value);
		}
		double ceiling = getNegLogCeiling(allValues);

		Map<String, String> returnMap = new LinkedHashMap<>();
		for (Object key: obj.keySet()) {
			Object value = obj.get(key);
			if (value instanceof JSONArray)
				returnMap.put(key.toString(), toNegLogJSArray((JSONArray)value, ceiling));
			else
				returnMap.put(key.toString(), String.valueOf(value));
		}
		return returnMap;
	}
	public static Map<String, String> getMapLog(String data) throws ParseException {
		JSONParser parser = new JSONParser();
		Map<String, Object> obj = (Map)parser.parse(data, factory);
		Map<String, String> returnMap = new LinkedHashMap<>();
		for (Object key: obj.keySet()) {
			String strKey = key.toString();
			returnMap.put(strKey, arrayToStringLog(obj.get(key)));
		}
		return returnMap;
	}

	public static Map<String, List<?>> getListMap(String data) throws ParseException {
		JSONParser parser = new JSONParser();
		Map<String, Object> obj = (Map)parser.parse(data, factory);
		Map<String, List<?>> returnMap = new LinkedHashMap<>();
		for (Object key: obj.keySet()) {
			String strKey = key.toString();
			returnMap.put(strKey, stringToList((JSONArray)obj.get(key)));
		}
		return returnMap;
	}

	public static List<String> csvToList(String str) {
		// Handle quotes
		String[] splitString = str.split("\t",-1);
		if (splitString.length == 1)
			splitString = str.split(",",-1);

		return Arrays.asList(splitString);
	}

	public static String csvToJSONArray(String str) {
		if (str == null)
			return "null";

		// already JSON string?
		if (str.startsWith("["))
			return str;

		// Handle quotes
		String[] splitString = str.split("\t",-1);
		if (splitString.length == 1)
			splitString = str.split(",",-1);

		return toJSArray(Arrays.asList(splitString));
	}

	public static String arrayToStringLog(Object obj) {
		if (obj instanceof JSONArray) {
			JSONArray arr = (JSONArray) obj;
			StringBuilder builder = new StringBuilder();
		 	builder.append("[");
			for (Object v: arr) {
				double value;
				if (v instanceof Double)
					value = (Double)v;
				else
					value = Double.parseDouble(v.toString());

				if (value != 0.0)
					value = Math.log10(value);
				else
					value = Double.NaN;

				builder.append("'"+String.valueOf(value)+"',");
			}
			return builder.substring(0,builder.length()-1).toString()+"]";
		} else {
			return obj.toString();
		}
	}

	public static String arrayToString(Object obj) {
		if (obj instanceof JSONArray) {
			return toJSArray((JSONArray) obj);
		} else {
			return obj.toString();
		}
	}

	public static String indicesToString(List<?> strList, int nth) {
		StringBuilder builder = new StringBuilder();
		builder.append("[");
		for (int i = 0; i < strList.size()-1; i += nth) {
			builder.append(i+",");
		}
		builder.append(strList.size()-1+"]");
		return builder.toString();
	}

	public static String listToString(List<?> strList) {
		return listToString(strList,1);
	}

	public static String listToString(List<?> strList, int nth) {
		List<Object> values = new ArrayList<>();
		for (int i = 0; i < strList.size()-1; i += nth)
			values.add(strList.get(i));
		if (!strList.isEmpty())
			values.add(strList.get(strList.size()-1)); // Always include the last one
		return toJSArray(values);
	}

	public static List<String> stringToList(JSONArray arr) {
		List<String> list = new ArrayList<>();
		for (Object v: arr) {
			list.add(v == null ? null : v.toString());
		}
		return list;
	}

	public static List<String> stringToList(String str) throws ParseException {
		JSONParser parser = new JSONParser();
		Object obj = parser.parse(str);
		if (obj instanceof JSONArray) {
			return stringToList((JSONArray)obj);
		}
		return null;
	}

	public static boolean haveTabID(String jsonResult, String tabID) {
		JSONParser parser = new JSONParser();
		try {
			Object obj = parser.parse(jsonResult);
			if (obj instanceof JSONArray) {
				JSONArray browserList = (JSONArray) obj;
				for (Object browserObj: browserList) {
					JSONObject browser = (JSONObject) browserObj;
					if (browser.containsKey("id") && browser.get("id").toString().equals(tabID))
						return true;
				}
			}
			return false;
		} catch (ParseException pe) {
			System.out.println("Unable to parse return from cyBrowser: "+pe.toString());
			return false;
		}
	}

	public static List<String> makeUnique(List<String> list) {
		// Create a map to keep track of the number of times we've seen a term
		Map<String, Integer> termMap = new HashMap<>();
		List<String> newTerms = new ArrayList<>();
		for (String term: list) {
			if (termMap.containsKey(term)) {
				int inserts = termMap.get(term);
				String newTerm = "";
				for (int i = 0; i < inserts; i++)
					newTerm = " "+newTerm;
				newTerms.add(newTerm+term);
				termMap.put(term, inserts+1);
			} else {
				termMap.put(term, 1);
				newTerms.add(term);
			}
		}
		return newTerms;
	}

	static class MyContainerFactory implements ContainerFactory {
		/**
		 * @return A Map instance to store JSON object, or null if you want to use org.json.simple.JSONObject.
		 */
		public Map createObjectContainer() {
			return new LinkedHashMap();
		}

		/**
		 * @return A List instance to store JSON array, or null if you want to use org.json.simple.JSONArray. 
		 */
		public List creatArrayContainer() {
			return null;
		}
	}

}
