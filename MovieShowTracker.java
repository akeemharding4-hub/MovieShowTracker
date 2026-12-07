import javax.swing.*;
import javax.swing.table.*;
import java.awt.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import java.util.Base64;

public class MovieShowTracker {
    static class Item {
        String title, type, genre, status, notes;
        int year, rating;
        Item(String title, String type, String genre, int year, String status, int rating, String notes) {
            this.title=title; this.type=type; this.genre=genre; this.year=year;
            this.status=status; this.rating=rating; this.notes=notes;
        }
    }
    private final List<Item> items = new ArrayList<>();
    private final Path saveFile = Paths.get(System.getProperty("user.home"), ".movie-show-tracker", "collection.txt");
    private final DefaultTableModel model = new DefaultTableModel(new Object[]{"Title","Type","Genre","Year","Status","Rating"},0) {
        public boolean isCellEditable(int r,int c){return false;}
    };
    private final JTable table = new JTable(model);
    private final JTextField search = new JTextField(22);
    private final JComboBox<String> filter = new JComboBox<>(new String[]{"All", "Movie", "TV Show"});
    private final JLabel count = new JLabel(" ");
    private final List<Integer> visibleIndices = new ArrayList<>();
    private final JFrame frame = new JFrame("Movie & TV Show Tracker");

    public MovieShowTracker() {
        load();
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(980, 590);
        frame.setMinimumSize(new Dimension(740, 440));
        frame.setLocationRelativeTo(null);
        JPanel top = new JPanel(new BorderLayout(12,12));
        top.setBorder(BorderFactory.createEmptyBorder(16,16,12,16));
        JLabel heading = new JLabel("Movie & TV Show Tracker");
        heading.setFont(heading.getFont().deriveFont(Font.BOLD, 23f));
        top.add(heading, BorderLayout.NORTH);
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        controls.add(new JLabel("Search:")); controls.add(search);
        controls.add(new JLabel("Type:")); controls.add(filter);
        top.add(controls, BorderLayout.SOUTH);
        frame.add(top, BorderLayout.NORTH);
        table.setRowHeight(28);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoCreateRowSorter(true);
        table.getTableHeader().setReorderingAllowed(false);
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder(0,16,0,16));
        frame.add(scroll, BorderLayout.CENTER);
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setBorder(BorderFactory.createEmptyBorder(12,16,16,16));
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT,8,0));
        JButton add = new JButton("Add"); JButton edit = new JButton("Edit Selected");
        JButton remove = new JButton("Delete Selected"); JButton clear = new JButton("Clear Search");
        actions.add(add); actions.add(edit); actions.add(remove); actions.add(clear);
        bottom.add(actions, BorderLayout.WEST); bottom.add(count, BorderLayout.EAST);
        frame.add(bottom, BorderLayout.SOUTH);
        search.getDocument().addDocumentListener(new javax.swing.event.DocumentListener(){
            public void insertUpdate(javax.swing.event.DocumentEvent e){refresh();}
            public void removeUpdate(javax.swing.event.DocumentEvent e){refresh();}
            public void changedUpdate(javax.swing.event.DocumentEvent e){refresh();}
        });
        filter.addActionListener(e -> refresh());
        clear.addActionListener(e -> {search.setText("");filter.setSelectedIndex(0);});
        add.addActionListener(e -> editDialog(null));
        edit.addActionListener(e -> {int i=selectedIndex();if(i>=0)editDialog(items.get(i));});
        remove.addActionListener(e -> {int i=selectedIndex();if(i>=0 && JOptionPane.showConfirmDialog(frame,
            "Delete '"+items.get(i).title+"'?", "Confirm deletion", JOptionPane.YES_NO_OPTION)==JOptionPane.YES_OPTION){
                items.remove(i);save();refresh();
            }});
        refresh();frame.setVisible(true);
    }
    private int selectedIndex(){
        int row=table.getSelectedRow();
        if(row<0){JOptionPane.showMessageDialog(frame,"Select a row first.");return -1;}
        int m=table.convertRowIndexToModel(row);
        return visibleIndices.get(m);
    }
    private void refresh(){
        String q=search.getText().trim().toLowerCase(Locale.ROOT);
        String type=(String)filter.getSelectedItem();
        model.setRowCount(0);visibleIndices.clear();
        for(int i=0;i<items.size();i++){
            Item x=items.get(i);
            if(!"All".equals(type) && !x.type.equals(type))continue;
            if(!(x.title+" "+x.genre+" "+x.status+" "+x.notes).toLowerCase(Locale.ROOT).contains(q))continue;
            visibleIndices.add(i);
            model.addRow(new Object[]{x.title,x.type,x.genre,x.year,x.status,x.rating+"/10"});
        }
        count.setText(visibleIndices.size()+" shown / "+items.size()+" saved");
    }
    private void editDialog(Item old){
        JTextField title=new JTextField(old==null?"":old.title,25);
        JComboBox<String> type=new JComboBox<>(new String[]{"Movie","TV Show"});
        JTextField genre=new JTextField(old==null?"":old.genre,25);
        JTextField year=new JTextField(old==null?"":String.valueOf(old.year),8);
        JComboBox<String> status=new JComboBox<>(new String[]{"Plan to Watch","Watching","Completed","On Hold","Dropped"});
        JSpinner rating=new JSpinner(new SpinnerNumberModel(old==null?0:old.rating,0,10,1));
        JTextArea notes=new JTextArea(old==null?"":old.notes,4,25);
        notes.setLineWrap(true);notes.setWrapStyleWord(true);
        if(old!=null){type.setSelectedItem(old.type);status.setSelectedItem(old.status);}
        JPanel fields=new JPanel(new GridBagLayout());
        GridBagConstraints c=new GridBagConstraints();c.insets=new Insets(5,5,5,5);c.fill=GridBagConstraints.HORIZONTAL;
        String[] labels={"Title *","Type","Genre","Release year","Status","Rating (0-10)","Notes"};
        JComponent[] values={title,type,genre,year,status,rating,new JScrollPane(notes)};
        for(int i=0;i<labels.length;i++){
            c.gridx=0;c.gridy=i;c.weightx=0;fields.add(new JLabel(labels[i]),c);
            c.gridx=1;c.weightx=1;fields.add(values[i],c);
        }
        while(true){
            int choice=JOptionPane.showConfirmDialog(frame,fields,old==null?"Add Title":"Edit Title",JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE);
            if(choice!=JOptionPane.OK_OPTION)return;
            String t=title.getText().trim();int y;
            try{y=Integer.parseInt(year.getText().trim());}catch(NumberFormatException ex){y=0;}
            if(t.isEmpty()){JOptionPane.showMessageDialog(frame,"Title is required.");continue;}
            if(y<1880||y>2200){JOptionPane.showMessageDialog(frame,"Enter a valid release year (1880-2200).");continue;}
            Item next=new Item(t,(String)type.getSelectedItem(),genre.getText().trim(),y,
                (String)status.getSelectedItem(),(Integer)rating.getValue(),notes.getText());
            if(old==null)items.add(next);else items.set(items.indexOf(old),next);
            save();refresh();return;
        }
    }
    private static String enc(String s){return Base64.getEncoder().encodeToString(s.getBytes(StandardCharsets.UTF_8));}
    private static String dec(String s){return new String(Base64.getDecoder().decode(s),StandardCharsets.UTF_8);}
    private void save(){
        try{
            Files.createDirectories(saveFile.getParent());
            Path temp=Files.createTempFile(saveFile.getParent(),"tracker-",".tmp");
            try(BufferedWriter w=Files.newBufferedWriter(temp,StandardCharsets.UTF_8)){
                for(Item x:items){w.write(String.join("\t",enc(x.title),enc(x.type),enc(x.genre),
                    String.valueOf(x.year),enc(x.status),String.valueOf(x.rating),enc(x.notes)));w.newLine();}
            }
            try{Files.move(temp,saveFile,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
            catch(java.nio.file.AtomicMoveNotSupportedException e){Files.move(temp,saveFile,StandardCopyOption.REPLACE_EXISTING);}
        }catch(IOException ex){JOptionPane.showMessageDialog(frame,"Unable to save your collection:\n"+ex.getMessage(),"Save error",JOptionPane.ERROR_MESSAGE);}
    }
    private void load(){
        if(!Files.exists(saveFile))return;
        try{
            for(String line:Files.readAllLines(saveFile,StandardCharsets.UTF_8)){
                String[] a=line.split("\t",-1);
                if(a.length!=7)continue;
                try{items.add(new Item(dec(a[0]),dec(a[1]),dec(a[2]),Integer.parseInt(a[3]),dec(a[4]),Integer.parseInt(a[5]),dec(a[6])));}
                catch(RuntimeException badRow){System.err.println("Skipped malformed saved record.");}
            }
        }catch(IOException ex){JOptionPane.showMessageDialog(null,"Could not read saved data: "+ex.getMessage());}
    }
    public static void main(String[] args){SwingUtilities.invokeLater(MovieShowTracker::new);}
}
