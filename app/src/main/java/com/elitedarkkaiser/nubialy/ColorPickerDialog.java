package com.elitedarkkaiser.nubialy;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import java.util.function.IntConsumer;

/** Shared color selection entry point across Nubia-ly. */
final class ColorPickerDialog {
 private ColorPickerDialog(){}
 static AlertDialog show(AppCompatActivity activity,String title,String sampleText,int initial,IntConsumer use){
  return QsColorPickerDialog.show(activity,title,initial,use);
 }
}
